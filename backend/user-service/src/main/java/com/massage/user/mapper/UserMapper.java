package com.massage.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.massage.user.entity.User;
import org.apache.ibatis.annotations.Mapper;

/**
 * C 端用户 Mapper
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}
