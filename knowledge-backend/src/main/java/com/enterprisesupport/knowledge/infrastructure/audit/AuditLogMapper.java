package com.enterprisesupport.knowledge.infrastructure.audit;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprisesupport.knowledge.infrastructure.audit.AuditLogEntity;

@org.apache.ibatis.annotations.Mapper
public interface AuditLogMapper extends BaseMapper<AuditLogEntity> { }
