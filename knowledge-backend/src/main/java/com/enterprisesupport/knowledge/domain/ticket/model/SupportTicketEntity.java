package com.enterprisesupport.knowledge.domain.ticket.model;

import com.baomidou.mybatisplus.annotation.*;
import com.enterprisesupport.knowledge.domain.ticket.model.RagSuggestionStatus;
import com.enterprisesupport.knowledge.domain.ticket.model.TicketPriority;
import com.enterprisesupport.knowledge.domain.ticket.model.TicketStatus;
import java.time.OffsetDateTime;
import java.util.UUID;

@TableName(value = "support_tickets", schema = "knowledge_backend")
public class SupportTicketEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String ticketNo;
    private String workspaceId;
    private String title;
    private String description;
    private TicketPriority priority;
    private TicketStatus status;
    private UUID reporterAccountId;
    private UUID assigneeAccountId;
    private RagSuggestionStatus ragStatus;
    private String ragSuggestion;
    private String ragCitationsJson;
    private OffsetDateTime slaDueAt;
    private Boolean slaBreached;
    @Version
    private Integer version;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    private OffsetDateTime resolvedAt;
    private OffsetDateTime closedAt;
    public Long getId() { return id; }
    public void setId(Long value) { this.id = value; }
    public String getTicketNo() { return ticketNo; }
    public void setTicketNo(String value) { this.ticketNo = value; }
    public String getWorkspaceId() { return workspaceId; }
    public void setWorkspaceId(String value) { this.workspaceId = value; }
    public String getTitle() { return title; }
    public void setTitle(String value) { this.title = value; }
    public String getDescription() { return description; }
    public void setDescription(String value) { this.description = value; }
    public TicketPriority getPriority() { return priority; }
    public void setPriority(TicketPriority value) { this.priority = value; }
    public TicketStatus getStatus() { return status; }
    public void setStatus(TicketStatus value) { this.status = value; }
    public UUID getReporterAccountId() { return reporterAccountId; }
    public void setReporterAccountId(UUID value) { this.reporterAccountId = value; }
    public UUID getAssigneeAccountId() { return assigneeAccountId; }
    public void setAssigneeAccountId(UUID value) { this.assigneeAccountId = value; }
    public RagSuggestionStatus getRagStatus() { return ragStatus; }
    public void setRagStatus(RagSuggestionStatus value) { this.ragStatus = value; }
    public String getRagSuggestion() { return ragSuggestion; }
    public void setRagSuggestion(String value) { this.ragSuggestion = value; }
    public String getRagCitationsJson() { return ragCitationsJson; }
    public void setRagCitationsJson(String value) { this.ragCitationsJson = value; }
    public OffsetDateTime getSlaDueAt() { return slaDueAt; }
    public void setSlaDueAt(OffsetDateTime value) { this.slaDueAt = value; }
    public Boolean getSlaBreached() { return slaBreached; }
    public void setSlaBreached(Boolean value) { this.slaBreached = value; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer value) { this.version = value; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime value) { this.createdAt = value; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime value) { this.updatedAt = value; }
    public OffsetDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(OffsetDateTime value) { this.resolvedAt = value; }
    public OffsetDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(OffsetDateTime value) { this.closedAt = value; }
}
