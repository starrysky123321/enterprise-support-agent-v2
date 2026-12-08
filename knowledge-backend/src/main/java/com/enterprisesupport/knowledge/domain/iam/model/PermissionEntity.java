package com.enterprisesupport.knowledge.domain.iam.model;

import com.baomidou.mybatisplus.annotation.*;

@TableName(value = "permissions", schema = "knowledge_backend")
public class PermissionEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String name;
    private String resource;
    private String action;
    public Long getId() { return id; }
    public void setId(Long value) { this.id = value; }
    public String getCode() { return code; }
    public void setCode(String value) { this.code = value; }
    public String getName() { return name; }
    public void setName(String value) { this.name = value; }
    public String getResource() { return resource; }
    public void setResource(String value) { this.resource = value; }
    public String getAction() { return action; }
    public void setAction(String value) { this.action = value; }
}
