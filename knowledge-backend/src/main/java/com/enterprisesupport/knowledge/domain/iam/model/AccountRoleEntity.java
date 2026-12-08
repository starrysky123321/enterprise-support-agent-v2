package com.enterprisesupport.knowledge.domain.iam.model;

import com.baomidou.mybatisplus.annotation.*;

@TableName(value = "account_roles", schema = "knowledge_backend")
public class AccountRoleEntity {
    private java.util.UUID accountId;
    private Long roleId;
    public java.util.UUID getAccountId() { return accountId; }
    public void setAccountId(java.util.UUID value) { this.accountId = value; }
    public Long getRoleId() { return roleId; }
    public void setRoleId(Long value) { this.roleId = value; }
}
