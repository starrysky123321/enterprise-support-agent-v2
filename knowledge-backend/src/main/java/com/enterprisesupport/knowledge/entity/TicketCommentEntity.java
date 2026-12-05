package com.enterprisesupport.knowledge.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.enterprisesupport.knowledge.ticket.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@TableName(value = "ticket_comments", schema = "knowledge_backend")
public class TicketCommentEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ticketId;
    private UUID authorAccountId;
    private String authorName;
    private String content;
    private String commentType;
    private OffsetDateTime createdAt;
    public Long getId() { return id; }
    public void setId(Long value) { this.id = value; }
    public Long getTicketId() { return ticketId; }
    public void setTicketId(Long value) { this.ticketId = value; }
    public UUID getAuthorAccountId() { return authorAccountId; }
    public void setAuthorAccountId(UUID value) { this.authorAccountId = value; }
    public String getAuthorName() { return authorName; }
    public void setAuthorName(String value) { this.authorName = value; }
    public String getContent() { return content; }
    public void setContent(String value) { this.content = value; }
    public String getCommentType() { return commentType; }
    public void setCommentType(String value) { this.commentType = value; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime value) { this.createdAt = value; }
}
