package com.massage.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.admin.auth.AdminTokenService;
import com.massage.admin.dto.AdminSessionDTO;
import com.massage.admin.entity.AdminUser;
import com.massage.admin.mapper.AdminUserMapper;
import com.massage.admin.service.AdminAuthService;
import com.massage.admin.service.AdminSessionService;
import com.massage.admin.service.vo.AdminLoginVO;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 管理端认证实现（admin-service 领域内：账号库 massage_admin）
 */
@Service
@RequiredArgsConstructor
public class AdminAuthServiceImpl implements AdminAuthService {

    private final AdminUserMapper adminUserMapper;
    private final AdminTokenService adminTokenService;
    private final AdminSessionService adminSessionService;
    private final BCryptPasswordEncoder passwordEncoder;

    @Override
    public AdminLoginVO login(String username, String password) {
        AdminUser admin = adminUserMapper.selectOne(
                new LambdaQueryWrapper<AdminUser>().eq(AdminUser::getUsername, username));
        if (admin == null || !passwordEncoder.matches(password, admin.getPasswordHash())) {
            throw new BusinessException(MassageResultCode.ADMIN_LOGIN_FAILED);
        }
        if (admin.getStatus() == null || admin.getStatus() != 1) {
            throw new BusinessException(MassageResultCode.FORBIDDEN.getCode(), "账号已被禁用");
        }
        AdminSessionDTO session = adminSessionService.resolve(admin.getId());
        if (session == null) {
            throw new BusinessException(MassageResultCode.FORBIDDEN.getCode(), "账号未分配角色");
        }
        return new AdminLoginVO(adminTokenService.create(admin.getId()), toVo(admin, session));
    }

    @Override
    public AdminLoginVO.AdminUserVO me(Long adminUserId) {
        AdminUser admin = adminUserMapper.selectById(adminUserId);
        if (admin == null) {
            throw new BusinessException(MassageResultCode.USER_NOT_FOUND);
        }
        AdminSessionDTO session = adminSessionService.resolve(adminUserId);
        if (session == null) {
            throw new BusinessException(MassageResultCode.FORBIDDEN.getCode(), "账号未分配角色");
        }
        return toVo(admin, session);
    }

    @Override
    public void logout(String jti) {
        adminTokenService.revokeJti(jti);
    }

    private AdminLoginVO.AdminUserVO toVo(AdminUser admin, AdminSessionDTO session) {
        return new AdminLoginVO.AdminUserVO(
                admin.getId(), admin.getUsername(), admin.getRealName(),
                admin.getUserType(), admin.getAgentId(), admin.getCityCode(),
                session.getRoleCode(), session.getRoleName(), session.getDataScope(),
                session.getPermCodes());
    }
}
