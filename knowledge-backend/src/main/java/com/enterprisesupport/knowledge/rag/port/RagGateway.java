package com.enterprisesupport.knowledge.rag.port;
public interface RagGateway {
    RagSuggestionResult suggestForTicket(String workspaceId, String title, String description, String traceId);
    RagHealthStatus health();
}
