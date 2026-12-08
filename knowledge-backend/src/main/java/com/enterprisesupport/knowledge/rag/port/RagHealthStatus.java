package com.enterprisesupport.knowledge.rag.port;

import com.enterprisesupport.knowledge.rag.adapter.RagCircuitBreaker;
public record RagHealthStatus(boolean available, RagCircuitBreaker.Snapshot circuit) { }
