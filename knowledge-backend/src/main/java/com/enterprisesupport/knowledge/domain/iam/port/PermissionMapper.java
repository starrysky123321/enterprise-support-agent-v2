package com.enterprisesupport.knowledge.domain.iam.port;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprisesupport.knowledge.domain.iam.model.PermissionEntity;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.*;
@org.apache.ibatis.annotations.Mapper
public interface PermissionMapper extends BaseMapper<PermissionEntity> {
    @Select("SELECT DISTINCT p.code FROM knowledge_backend.permissions p JOIN knowledge_backend.role_permissions rp ON rp.permission_id = p.id JOIN knowledge_backend.account_roles ar ON ar.role_id = rp.role_id WHERE ar.account_id = #{accountId} ORDER BY p.code")
    List<String> findCodesByAccountId(@Param("accountId") UUID accountId);
}
