package com.massage.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import com.massage.user.api.dto.UserAddressDTO;
import com.massage.user.entity.UserAddress;
import com.massage.user.mapper.UserAddressMapper;
import com.massage.user.service.AddressService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 用户上门地址服务实现
 */
@Service
@RequiredArgsConstructor
public class AddressServiceImpl implements AddressService {

    private final UserAddressMapper userAddressMapper;

    @Override
    @Transactional
    public UserAddressDTO add(Long userId, UserAddress address) {
        address.setId(null);
        address.setUserId(userId);
        if (isDefault(address)) {
            clearDefault(userId);
        }
        userAddressMapper.insert(address);
        return toDto(address);
    }

    @Override
    public List<UserAddressDTO> list(Long userId) {
        List<UserAddress> list = userAddressMapper.selectList(
                new LambdaQueryWrapper<UserAddress>()
                        .eq(UserAddress::getUserId, userId)
                        .orderByDesc(UserAddress::getIsDefault)
                        .orderByDesc(UserAddress::getUpdateTime));
        return list.stream().map(this::toDto).toList();
    }

    @Override
    @Transactional
    public UserAddressDTO update(Long userId, Long id, UserAddress address) {
        UserAddress exist = getOwned(userId, id);
        address.setId(id);
        address.setUserId(userId);
        if (isDefault(address)) {
            clearDefault(userId);
        }
        userAddressMapper.updateById(address);
        return toDto(getOwned(userId, id));
    }

    @Override
    public void delete(Long userId, Long id) {
        getOwned(userId, id);
        userAddressMapper.deleteById(id);
    }

    private UserAddress getOwned(Long userId, Long id) {
        UserAddress exist = userAddressMapper.selectById(id);
        if (exist == null || !exist.getUserId().equals(userId)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "地址不存在");
        }
        return exist;
    }

    private boolean isDefault(UserAddress address) {
        return address.getIsDefault() != null && address.getIsDefault() == 1;
    }

    private void clearDefault(Long userId) {
        UserAddress reset = new UserAddress();
        reset.setIsDefault(0);
        userAddressMapper.update(reset,
                new LambdaQueryWrapper<UserAddress>()
                        .eq(UserAddress::getUserId, userId)
                        .eq(UserAddress::getIsDefault, 1));
    }

    private UserAddressDTO toDto(UserAddress a) {
        UserAddressDTO dto = new UserAddressDTO();
        dto.setId(a.getId());
        dto.setCityCode(a.getCityCode());
        dto.setAddressDetail(a.getAddressDetail());
        dto.setLongitude(a.getLongitude());
        dto.setLatitude(a.getLatitude());
        dto.setContactName(a.getContactName());
        dto.setContactPhone(a.getContactPhone());
        dto.setIsDefault(a.getIsDefault());
        dto.setCreateTime(a.getCreateTime());
        return dto;
    }
}
