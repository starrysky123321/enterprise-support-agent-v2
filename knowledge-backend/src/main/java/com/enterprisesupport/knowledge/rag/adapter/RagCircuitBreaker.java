package com.enterprisesupport.knowledge.rag.adapter;
import java.time.*;
import java.util.concurrent.atomic.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
@Component
public class RagCircuitBreaker {
    public enum State { CLOSED, OPEN, HALF_OPEN }
    public record Snapshot(State state, int consecutiveFailures, Instant openUntil, long totalCalls, long totalDegraded) { }
    private record Circuit(State state, int failures, Instant until, int probes, long generation) { }
    public record Permit(long generation, State state) { }
    private final AtomicReference<Circuit> circuit = new AtomicReference<>(new Circuit(State.CLOSED, 0, null, 0, 0));
    private final AtomicLong calls = new AtomicLong(), degraded = new AtomicLong();
    private final int threshold, maxProbes;
    private final Duration duration;
    private final Clock clock;
    @org.springframework.beans.factory.annotation.Autowired
    public RagCircuitBreaker(@Value("${knowledge.rag.failure-threshold:5}") int threshold, @Value("${knowledge.rag.open-duration-seconds:30}") long seconds, @Value("${knowledge.rag.half-open-max-calls:2}") int maxProbes) { this(threshold, Duration.ofSeconds(seconds), maxProbes, Clock.systemUTC()); }
    RagCircuitBreaker(int threshold, Duration duration, int maxProbes, Clock clock) {
        if (threshold < 1 || maxProbes < 1 || duration.isNegative() || duration.isZero()) throw new IllegalArgumentException("Invalid circuit breaker configuration");
        this.threshold = threshold; this.duration = duration; this.maxProbes = maxProbes; this.clock = clock;
    }
    public Permit tryAcquire() {
        calls.incrementAndGet();
        for (;;) {
            Circuit c = circuit.get();
            if (c.state == State.OPEN) {
                if (clock.instant().isBefore(c.until)) return null;
                Circuit next = new Circuit(State.HALF_OPEN, c.failures, null, 1, c.generation + 1);
                if (circuit.compareAndSet(c, next)) return new Permit(next.generation, State.HALF_OPEN);
            } else if (c.state == State.HALF_OPEN) {
                if (c.probes >= maxProbes) return null;
                Circuit next = new Circuit(c.state, c.failures, null, c.probes + 1, c.generation);
                if (circuit.compareAndSet(c, next)) return new Permit(next.generation, c.state);
            } else return new Permit(c.generation, c.state);
        }
    }
    public void success(Permit permit) { if (permit == null) return; for (;;) { Circuit c = circuit.get(); if (c.generation != permit.generation || c.state != permit.state) return; Circuit next = new Circuit(State.CLOSED, 0, null, 0, c.state == State.HALF_OPEN ? c.generation + 1 : c.generation); if (circuit.compareAndSet(c, next)) return; } }
    public void failure(Permit permit) { if (permit == null) return; for (;;) { Circuit c = circuit.get(); if (c.generation != permit.generation || c.state != permit.state) return; int failures = c.failures + 1; boolean open = c.state == State.HALF_OPEN || failures >= threshold; Circuit next = new Circuit(open ? State.OPEN : State.CLOSED, failures, open ? clock.instant().plus(duration) : null, 0, open ? c.generation + 1 : c.generation); if (circuit.compareAndSet(c, next)) return; } }
    public void recordDegraded() { degraded.incrementAndGet(); }
    public Snapshot snapshot() { Circuit c = circuit.get(); return new Snapshot(c.state, c.failures, c.until, calls.get(), degraded.get()); }
    public boolean isOpen() { Circuit c = circuit.get(); return c.state == State.OPEN && clock.instant().isBefore(c.until); }
}
