package com.massage.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.massage.admin.entity.Permission;
import org.apache.ibatis.annotations.Mapper;

/**
 * 权限点 Mapper
 */
@Mapper
public interface PermissionMapper extends BaseMapper<Permission> {
}
