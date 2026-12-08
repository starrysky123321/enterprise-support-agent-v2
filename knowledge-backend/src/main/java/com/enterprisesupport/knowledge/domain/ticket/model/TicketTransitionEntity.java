package com.enterprisesupport.knowledge.domain.ticket.model;

import com.baomidou.mybatisplus.annotation.*;
import com.enterprisesupport.knowledge.domain.ticket.model.TicketStatus;
import java.time.OffsetDateTime;
import java.util.UUID;

@TableName(value = "ticket_transitions", schema = "knowledge_backend")
public class TicketTransitionEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ticketId;
    private TicketStatus fromStatus;
    private TicketStatus toStatus;
    private UUID operatorAccountId;
    private String operatorName;
    private String reason;
    private OffsetDateTime createdAt;
    public Long getId() { return id; }
    public void setId(Long value) { this.id = value; }
    public Long getTicketId() { return ticketId; }
    public void setTicketId(Long value) { this.ticketId = value; }
    public TicketStatus getFromStatus() { return fromStatus; }
    public void setFromStatus(TicketStatus value) { this.fromStatus = value; }
    public TicketStatus getToStatus() { return toStatus; }
    public void setToStatus(TicketStatus value) { this.toStatus = value; }
    public UUID getOperatorAccountId() { return operatorAccountId; }
    public void setOperatorAccountId(UUID value) { this.operatorAccountId = value; }
    public String getOperatorName() { return operatorName; }
    public void setOperatorName(String value) { this.operatorName = value; }
    public String getReason() { return reason; }
    public void setReason(String value) { this.reason = value; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime value) { this.createdAt = value; }
}
