package com.enterprisesupport.knowledge.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprisesupport.knowledge.entity.RoleEntity;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.*;
public interface RoleMapper extends BaseMapper<RoleEntity> {
    @Select("SELECT r.code FROM knowledge_backend.roles r JOIN knowledge_backend.account_roles ar ON ar.role_id = r.id WHERE ar.account_id = #{accountId} ORDER BY r.code")
    List<String> findCodesByAccountId(@Param("accountId") UUID accountId);
}
