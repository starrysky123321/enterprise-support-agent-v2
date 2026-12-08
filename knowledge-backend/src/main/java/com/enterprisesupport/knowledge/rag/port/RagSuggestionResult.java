package com.enterprisesupport.knowledge.rag.port;
public record RagSuggestionResult(Status status, String answer, String citationsJson, long latencyMs, String degradedReason) {
    public enum Status { READY, DEGRADED, NO_EVIDENCE }
    public static RagSuggestionResult degraded(String reason, long latencyMs) { return new RagSuggestionResult(Status.DEGRADED, null, null, latencyMs, reason); }
}
