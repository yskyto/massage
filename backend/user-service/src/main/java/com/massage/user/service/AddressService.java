package com.massage.user.service;

import com.massage.user.api.dto.UserAddressDTO;
import com.massage.user.entity.UserAddress;

import java.util.List;

/**
 * 用户上门地址服务
 */
public interface AddressService {

    /** 新增地址（设为默认时自动清理旧默认） */
    UserAddressDTO add(Long userId, UserAddress address);

    /** 当前用户地址列表（默认地址优先） */
    List<UserAddressDTO> list(Long userId);

    /** 更新地址（校验归属；设为默认时自动清理旧默认） */
    UserAddressDTO update(Long userId, Long id, UserAddress address);

    /** 删除地址（逻辑删除，校验归属） */
    void delete(Long userId, Long id);
}
