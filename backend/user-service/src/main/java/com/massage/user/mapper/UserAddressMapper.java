package com.massage.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.massage.user.entity.UserAddress;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户上门地址 Mapper
 */
@Mapper
public interface UserAddressMapper extends BaseMapper<UserAddress> {
}
