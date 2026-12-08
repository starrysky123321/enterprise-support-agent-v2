package com.enterprisesupport.knowledge.domain.iam.model;

import com.baomidou.mybatisplus.annotation.*;

@TableName(value = "roles", schema = "knowledge_backend")
public class RoleEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String name;
    private String description;
    private java.time.OffsetDateTime createdAt;
    public Long getId() { return id; }
    public void setId(Long value) { this.id = value; }
    public String getCode() { return code; }
    public void setCode(String value) { this.code = value; }
    public String getName() { return name; }
    public void setName(String value) { this.name = value; }
    public String getDescription() { return description; }
    public void setDescription(String value) { this.description = value; }
    public java.time.OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(java.time.OffsetDateTime value) { this.createdAt = value; }
}
