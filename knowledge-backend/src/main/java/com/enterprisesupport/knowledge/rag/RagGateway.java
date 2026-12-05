package com.enterprisesupport.knowledge.rag;
public interface RagGateway {
    RagSuggestionResult suggestForTicket(String workspaceId, String title, String description, String traceId);
    RagHealthStatus health();
}
