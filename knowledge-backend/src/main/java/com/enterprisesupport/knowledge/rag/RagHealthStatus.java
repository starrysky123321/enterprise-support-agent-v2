package com.enterprisesupport.knowledge.rag;
public record RagHealthStatus(boolean available, RagCircuitBreaker.Snapshot circuit) { }
