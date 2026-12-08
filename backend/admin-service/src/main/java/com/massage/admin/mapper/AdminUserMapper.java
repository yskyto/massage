package com.massage.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.massage.admin.entity.AdminUser;
import org.apache.ibatis.annotations.Mapper;

/**
 * 管理端账号 Mapper
 */
@Mapper
public interface AdminUserMapper extends BaseMapper<AdminUser> {
}
