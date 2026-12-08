package com.massage.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import com.massage.user.api.dto.AdminUserPageReq;
import com.massage.user.api.dto.UserAdminDTO;
import com.massage.user.api.dto.UserAdminDetailDTO;
import com.massage.user.api.dto.UserDTO;
import com.massage.user.api.dto.UserPageResult;
import com.massage.user.auth.SmsCodeService;
import com.massage.user.auth.TokenService;
import com.massage.user.entity.User;
import com.massage.user.mapper.UserMapper;
import com.massage.user.service.AddressService;
import com.massage.user.service.UserService;
import com.massage.user.service.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;

/**
 * C 端用户服务实现
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    /** 用户列表最大单页条数 */
    private static final int MAX_PAGE_SIZE = 100;

    private final UserMapper userMapper;
    private final SmsCodeService smsCodeService;
    private final TokenService tokenService;
    private final AddressService addressService;

    @Override
    public UserDTO getById(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(MassageResultCode.USER_NOT_FOUND);
        }
        return toDto(user);
    }

    @Override
    public String getPhoneById(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(MassageResultCode.USER_NOT_FOUND);
        }
        return user.getPhone();
    }

    @Override
    public boolean checkEnabled(Long id) {
        User user = userMapper.selectById(id);
        return user != null && user.getStatus() != null && user.getStatus() == 1;
    }

    @Override
    public LoginVO register(String phone, String smsCode) {
        if (!smsCodeService.verify(phone, smsCode)) {
            throw new BusinessException(MassageResultCode.SMS_CODE_ERROR);
        }
        Long exists = userMapper.selectCount(
                new LambdaQueryWrapper<User>().eq(User::getPhone, phone));
        if (exists != null && exists > 0) {
            throw new BusinessException(MassageResultCode.PHONE_ALREADY_REGISTERED);
        }
        User user = new User();
        user.setPhone(phone);
        user.setNickname("用户" + phone.substring(phone.length() - 4));
        user.setIsRealAuth(0);
        user.setStatus(1);
        userMapper.insert(user);
        return buildLogin(user);
    }

    @Override
    public LoginVO login(String phone, String smsCode) {
        if (!smsCodeService.verify(phone, smsCode)) {
            throw new BusinessException(MassageResultCode.SMS_CODE_ERROR);
        }
        User user = userMapper.selectOne(
                new LambdaQueryWrapper<User>().eq(User::getPhone, phone));
        if (user == null) {
            throw new BusinessException(MassageResultCode.USER_NOT_FOUND);
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(MassageResultCode.FORBIDDEN.getCode(), "账号已被禁用");
        }
        return buildLogin(user);
    }

    @Override
    public UserDTO realAuth(Long userId, String realName, String idCard) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(MassageResultCode.USER_NOT_FOUND);
        }
        // TODO 正式版对接第三方实名/人脸核验，此处 mock 直接通过
        user.setRealName(realName);
        user.setIdCardHash(sha256Hex(idCard));
        user.setIsRealAuth(1);
        userMapper.updateById(user);
        return toDto(user);
    }

    @Override
    public UserPageResult pageUsers(AdminUserPageReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        int page = req.getPage() == null || req.getPage() < 1 ? 1 : req.getPage();
        int size = req.getSize() == null || req.getSize() < 1 ? 10 : Math.min(req.getSize(), MAX_PAGE_SIZE);

        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(req.getPhone())) {
            wrapper.like(User::getPhone, req.getPhone());
        }
        if (req.getIsRealAuth() != null) {
            wrapper.eq(User::getIsRealAuth, req.getIsRealAuth());
        }
        if (req.getStatus() != null) {
            wrapper.eq(User::getStatus, req.getStatus());
        }
        // 数据权限收窄（标准模型）：cityCodes 非空按集合过滤（空=无可见数据）；null 走旧模型 dataScope
        List<String> cityCodes = req.getCityCodes();
        if (cityCodes != null) {
            if (cityCodes.isEmpty()) {
                UserPageResult empty = new UserPageResult();
                empty.setTotal(0L);
                empty.setList(List.of());
                return empty;
            }
            wrapper.in(User::getCityCode, cityCodes);
        } else {
            // 旧模型：0 全部（不过滤）；1 本城市（按归属城市）；2 仅本人（用户列表无本人维度，返回空）
            Integer dataScope = req.getDataScope() == null ? 0 : req.getDataScope();
            if (dataScope == 1) {
                if (!StringUtils.hasText(req.getCityCode())) {
                    // 本城市角色未配置归属城市：无可视数据
                    UserPageResult empty = new UserPageResult();
                    empty.setTotal(0L);
                    empty.setList(List.of());
                    return empty;
                }
                wrapper.eq(User::getCityCode, req.getCityCode());
            } else if (dataScope == 2) {
                UserPageResult empty = new UserPageResult();
                empty.setTotal(0L);
                empty.setList(List.of());
                return empty;
            }
        }
        wrapper.orderByDesc(User::getId);

        Page<User> result = userMapper.selectPage(Page.of(page, size), wrapper);
        UserPageResult pageResult = new UserPageResult();
        pageResult.setTotal(result.getTotal());
        pageResult.setList(result.getRecords().stream().map(this::toAdminDto).collect(Collectors.toList()));
        return pageResult;
    }

    @Override
    public UserAdminDetailDTO getAdminDetail(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(MassageResultCode.USER_NOT_FOUND);
        }
        UserAdminDetailDTO dto = new UserAdminDetailDTO();
        dto.setId(user.getId());
        dto.setPhone(maskPhone(user.getPhone()));
        dto.setNickname(user.getNickname());
        dto.setAvatar(user.getAvatar());
        dto.setRealName(user.getIsRealAuth() != null && user.getIsRealAuth() == 1 ? user.getRealName() : null);
        dto.setCityCode(user.getCityCode());
        dto.setIsRealAuth(user.getIsRealAuth());
        dto.setStatus(user.getStatus());
        dto.setCreateTime(user.getCreateTime());
        dto.setUpdateTime(user.getUpdateTime());
        dto.setAddresses(addressService.list(user.getId()));
        return dto;
    }

    @Override
    public void updateStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(MassageResultCode.USER_NOT_FOUND);
        }
        user.setStatus(status);
        userMapper.updateById(user);
    }

    @Override
    public Long countUsers() {
        Long n = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getIsDeleted, 0));
        return n == null ? 0L : n;
    }

    private LoginVO buildLogin(User user) {
        return new LoginVO(tokenService.create(user.getId()), toDto(user));
    }

    /** 对外 DTO：手机号脱敏展示 */
    private UserDTO toDto(User user) {
        UserDTO dto = new UserDTO();
        dto.setId(user.getId());
        dto.setPhone(maskPhone(user.getPhone()));
        dto.setNickname(user.getNickname());
        dto.setAvatar(user.getAvatar());
        dto.setRealNameStatus(user.getIsRealAuth());
        dto.setCreateTime(user.getCreateTime());
        return dto;
    }

    /** 管理端列表项：手机号同样脱敏，真实姓名仅已实名用户展示 */
    private UserAdminDTO toAdminDto(User user) {
        UserAdminDTO dto = new UserAdminDTO();
        dto.setId(user.getId());
        dto.setPhone(maskPhone(user.getPhone()));
        dto.setNickname(user.getNickname());
        dto.setRealName(user.getIsRealAuth() != null && user.getIsRealAuth() == 1 ? user.getRealName() : null);
        dto.setIsRealAuth(user.getIsRealAuth());
        dto.setCityCode(user.getCityCode());
        dto.setStatus(user.getStatus());
        dto.setCreateTime(user.getCreateTime());
        return dto;
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private String sha256Hex(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            // JDK 必含 SHA-256，仅兜底
            return DigestUtils.md5DigestAsHex(text.getBytes(StandardCharsets.UTF_8));
        }
    }
}
