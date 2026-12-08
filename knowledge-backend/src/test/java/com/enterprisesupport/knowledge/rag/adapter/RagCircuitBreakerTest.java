package com.enterprisesupport.knowledge.rag.adapter;
import static org.junit.jupiter.api.Assertions.*;
import java.time.*;
import org.junit.jupiter.api.Test;
class RagCircuitBreakerTest {
    static class MutableClock extends Clock { Instant now=Instant.parse("2026-01-01T00:00:00Z"); public ZoneId getZone(){return ZoneOffset.UTC;} public Clock withZone(ZoneId z){return this;} public Instant instant(){return now;} }
    @Test void opensProbesAndRecovers() {
        var clock=new MutableClock(); var breaker=new RagCircuitBreaker(2,Duration.ofSeconds(30),2,clock);
        breaker.failure(breaker.tryAcquire()); assertEquals(RagCircuitBreaker.State.CLOSED,breaker.snapshot().state());
        breaker.failure(breaker.tryAcquire()); assertEquals(RagCircuitBreaker.State.OPEN,breaker.snapshot().state()); assertNull(breaker.tryAcquire());
        clock.now=clock.now.plusSeconds(30); var probe=breaker.tryAcquire(); assertEquals(RagCircuitBreaker.State.HALF_OPEN,breaker.snapshot().state()); breaker.failure(probe); assertEquals(RagCircuitBreaker.State.OPEN,breaker.snapshot().state());
        clock.now=clock.now.plusSeconds(30); probe=breaker.tryAcquire(); var other=breaker.tryAcquire(); assertNull(breaker.tryAcquire()); breaker.success(probe); breaker.failure(other); assertEquals(RagCircuitBreaker.State.CLOSED,breaker.snapshot().state()); assertEquals(0,breaker.snapshot().consecutiveFailures());
    }
}
