package com.enterprisesupport.knowledge.domain.iam.port;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.enterprisesupport.knowledge.domain.iam.model.AccountRoleEntity;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.*;
@org.apache.ibatis.annotations.Mapper
public interface AccountRoleMapper extends BaseMapper<AccountRoleEntity> {
    @Insert("INSERT INTO knowledge_backend.account_roles (account_id, role_id) SELECT #{accountId}, id FROM knowledge_backend.roles WHERE code = #{roleCode} ON CONFLICT DO NOTHING")
    int assign(@Param("accountId") UUID accountId, @Param("roleCode") String roleCode);
}
