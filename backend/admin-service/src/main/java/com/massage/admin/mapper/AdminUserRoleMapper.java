package com.massage.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.massage.admin.entity.AdminUserRole;
import org.apache.ibatis.annotations.Mapper;

/**
 * 管理账号-角色关联 Mapper
 */
@Mapper
public interface AdminUserRoleMapper extends BaseMapper<AdminUserRole> {
}
