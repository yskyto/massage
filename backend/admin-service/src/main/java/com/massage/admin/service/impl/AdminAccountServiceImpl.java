package com.massage.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.massage.admin.entity.AdminUser;
import com.massage.admin.entity.AdminUserRole;
import com.massage.admin.entity.Role;
import com.massage.admin.mapper.AdminUserMapper;
import com.massage.admin.mapper.AdminUserRoleMapper;
import com.massage.admin.mapper.RoleMapper;
import com.massage.admin.service.AdminAccountService;
import com.massage.admin.service.AdminOrgService;
import com.massage.admin.service.vo.AccountPageResult;
import com.massage.admin.service.vo.AdminAccountCreateReq;
import com.massage.admin.service.vo.AdminAccountUpdateReq;
import com.massage.admin.service.vo.AdminAccountVO;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 管理端账号服务实现（massage_admin 库）
 */
@Service
@RequiredArgsConstructor
public class AdminAccountServiceImpl implements AdminAccountService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AdminUserMapper adminUserMapper;
    private final AdminUserRoleMapper adminUserRoleMapper;
    private final RoleMapper roleMapper;
    private final BCryptPasswordEncoder passwordEncoder;
    private final AdminOrgService adminOrgService;

    @Override
    public AccountPageResult page(Integer page, Integer size, String keyword) {
        int p = page == null || page < 1 ? 1 : page;
        int s = size == null || size < 1 ? 10 : Math.min(size, MAX_PAGE_SIZE);
        LambdaQueryWrapper<AdminUser> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.like(AdminUser::getUsername, keyword.trim());
        }
        wrapper.orderByDesc(AdminUser::getId);
        Page<AdminUser> result = adminUserMapper.selectPage(Page.of(p, s), wrapper);
        AccountPageResult pageResult = new AccountPageResult();
        pageResult.setTotal(result.getTotal());
        pageResult.setList(result.getRecords().stream().map(this::toVo).collect(Collectors.toList()));
        return pageResult;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminAccountVO create(AdminAccountCreateReq req) {
        if (req == null || !StringUtils.hasText(req.getUsername()) || !StringUtils.hasText(req.getPassword())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Long exists = adminUserMapper.selectCount(
                new LambdaQueryWrapper<AdminUser>().eq(AdminUser::getUsername, req.getUsername().trim()));
        if (exists != null && exists > 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "用户名已存在");
        }
        Role role = requireRole(req.getRoleId());
        requireOrg(req.getOrgId());
        requireStore(req, role);
        AdminUser admin = new AdminUser();
        admin.setUsername(req.getUsername().trim());
        admin.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        admin.setRealName(req.getRealName());
        admin.setUserType(req.getUserType() == null ? 0 : req.getUserType());
        admin.setAgentId(req.getAgentId());
        admin.setCityCode(req.getCityCode());
        admin.setOrgId(req.getOrgId());
        admin.setStoreId(req.getStoreId());
        admin.setStatus(1);
        adminUserMapper.insert(admin);
        bindRole(admin.getId(), role.getId());
        return toVo(admin);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminAccountVO update(Long id, AdminAccountUpdateReq req) {
        if (id == null || req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        AdminUser admin = adminUserMapper.selectById(id);
        if (admin == null) {
            throw new BusinessException(MassageResultCode.USER_NOT_FOUND.getCode(), "账号不存在");
        }
        Role role = requireRole(req.getRoleId());
        requireOrg(req.getOrgId());
        requireStore(req, role);
        admin.setRealName(req.getRealName());
        admin.setUserType(req.getUserType() == null ? 0 : req.getUserType());
        admin.setAgentId(req.getAgentId());
        admin.setCityCode(req.getCityCode());
        admin.setOrgId(req.getOrgId());
        admin.setStoreId(req.getStoreId());
        admin.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        adminUserMapper.updateById(admin);
        // 重绑角色：删除旧关联，绑定新角色
        adminUserRoleMapper.delete(new LambdaQueryWrapper<AdminUserRole>()
                .eq(AdminUserRole::getAdminUserId, id));
        bindRole(id, role.getId());
        return toVo(admin);
    }

    @Override
    public void updateStatus(Long id, Integer status) {
        if (id == null || status == null || (status != 0 && status != 1)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        AdminUser admin = adminUserMapper.selectById(id);
        if (admin == null) {
            throw new BusinessException(MassageResultCode.USER_NOT_FOUND.getCode(), "账号不存在");
        }
        admin.setStatus(status);
        adminUserMapper.updateById(admin);
    }

    @Override
    public void resetPassword(Long id, String newPassword) {
        if (id == null || !StringUtils.hasText(newPassword)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        AdminUser admin = adminUserMapper.selectById(id);
        if (admin == null) {
            throw new BusinessException(MassageResultCode.USER_NOT_FOUND.getCode(), "账号不存在");
        }
        admin.setPasswordHash(passwordEncoder.encode(newPassword));
        adminUserMapper.updateById(admin);
    }

    private Role requireRole(Long roleId) {
        if (roleId == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "请选择角色");
        }
        Role role = roleMapper.selectById(roleId);
        if (role == null || role.getStatus() == null || role.getStatus() != 1) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "角色不存在或已停用");
        }
        return role;
    }

    /** 组织可选（可为空；非空时校验存在且启用） */
    private void requireOrg(Long orgId) {
        if (orgId == null) {
            return;
        }
        adminOrgService.get(orgId);
    }

    /** 门店管理员必须绑定门店；其他角色门店可为空 */
    private void requireStore(AdminAccountCreateReq req, Role role) {
        if (role != null && "store_admin".equals(role.getRoleCode()) && req.getStoreId() == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "门店管理员必须绑定门店");
        }
    }

    private void requireStore(AdminAccountUpdateReq req, Role role) {
        if (role != null && "store_admin".equals(role.getRoleCode()) && req.getStoreId() == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "门店管理员必须绑定门店");
        }
    }

    private void bindRole(Long adminUserId, Long roleId) {
        AdminUserRole link = new AdminUserRole();
        link.setAdminUserId(adminUserId);
        link.setRoleId(roleId);
        adminUserRoleMapper.insert(link);
    }

    private AdminAccountVO toVo(AdminUser admin) {
        AdminAccountVO vo = new AdminAccountVO();
        vo.setId(admin.getId());
        vo.setUsername(admin.getUsername());
        vo.setRealName(admin.getRealName());
        vo.setUserType(admin.getUserType());
        vo.setAgentId(admin.getAgentId());
        vo.setCityCode(admin.getCityCode());
        vo.setOrgId(admin.getOrgId());
        vo.setOrgName(adminOrgService.getOrgName(admin.getOrgId()));
        vo.setStoreId(admin.getStoreId());
        vo.setStatus(admin.getStatus());
        vo.setCreateTime(admin.getCreateTime());
        AdminUserRole link = adminUserRoleMapper.selectOne(
                new LambdaQueryWrapper<AdminUserRole>()
                        .eq(AdminUserRole::getAdminUserId, admin.getId())
                        .orderByAsc(AdminUserRole::getId)
                        .last("limit 1"));
        if (link != null) {
            Role role = roleMapper.selectById(link.getRoleId());
            if (role != null) {
                vo.setRoleId(role.getId());
                vo.setRoleCode(role.getRoleCode());
                vo.setRoleName(role.getRoleName());
                vo.setDataScope(role.getDataScope());
            }
        }
        return vo;
    }
}
