package com.massage.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.massage.admin.entity.Permission;
import com.massage.admin.entity.Role;
import com.massage.admin.entity.RolePermission;
import com.massage.admin.mapper.PermissionMapper;
import com.massage.admin.mapper.RoleMapper;
import com.massage.admin.mapper.RolePermissionMapper;
import com.massage.admin.service.AdminRoleService;
import com.massage.admin.service.vo.PermissionVO;
import com.massage.admin.service.vo.RoleCreateReq;
import com.massage.admin.service.vo.RolePageResult;
import com.massage.admin.service.vo.RoleUpdateReq;
import com.massage.admin.service.vo.RoleVO;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 管理端角色服务实现（massage_admin 库）
 */
@Service
@RequiredArgsConstructor
public class AdminRoleServiceImpl implements AdminRoleService {

    private static final int MAX_PAGE_SIZE = 100;

    private final RoleMapper roleMapper;
    private final RolePermissionMapper rolePermissionMapper;
    private final PermissionMapper permissionMapper;

    @Override
    public RolePageResult page(Integer page, Integer size, String keyword) {
        int p = page == null || page < 1 ? 1 : page;
        int s = size == null || size < 1 ? 10 : Math.min(size, MAX_PAGE_SIZE);
        LambdaQueryWrapper<Role> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            wrapper.like(Role::getRoleName, keyword.trim()).or().like(Role::getRoleCode, keyword.trim());
        }
        wrapper.orderByAsc(Role::getId);
        Page<Role> result = roleMapper.selectPage(Page.of(p, s), wrapper);
        RolePageResult pageResult = new RolePageResult();
        pageResult.setTotal(result.getTotal());
        pageResult.setList(result.getRecords().stream().map(this::toVo).collect(Collectors.toList()));
        return pageResult;
    }

    @Override
    public List<RoleVO> listAllEnabled() {
        return roleMapper.selectList(new LambdaQueryWrapper<Role>().eq(Role::getStatus, 1))
                .stream().map(this::toVo).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleVO create(RoleCreateReq req) {
        if (req == null || !StringUtils.hasText(req.getRoleCode()) || !StringUtils.hasText(req.getRoleName())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Long exists = roleMapper.selectCount(
                new LambdaQueryWrapper<Role>().eq(Role::getRoleCode, req.getRoleCode().trim()));
        if (exists != null && exists > 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "角色编码已存在");
        }
        Role role = new Role();
        role.setRoleCode(req.getRoleCode().trim());
        role.setRoleName(req.getRoleName().trim());
        role.setDataScope(req.getDataScope() == null ? 0 : req.getDataScope());
        role.setStatus(1);
        roleMapper.insert(role);
        return toVo(role);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleVO update(Long id, RoleUpdateReq req) {
        if (id == null || req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Role role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "角色不存在");
        }
        if (StringUtils.hasText(req.getRoleName())) {
            role.setRoleName(req.getRoleName().trim());
        }
        if (req.getDataScope() != null) {
            role.setDataScope(req.getDataScope());
        }
        if (req.getStatus() != null) {
            role.setStatus(req.getStatus());
        }
        roleMapper.updateById(role);
        return toVo(role);
    }

    @Override
    public void updateStatus(Long id, Integer status) {
        if (id == null || status == null || (status != 0 && status != 1)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Role role = roleMapper.selectById(id);
        if (role == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "角色不存在");
        }
        role.setStatus(status);
        roleMapper.updateById(role);
    }

    @Override
    public List<PermissionVO> listPermissions() {
        return permissionMapper.selectList(
                        new LambdaQueryWrapper<Permission>().eq(Permission::getStatus, 1)
                                .orderByAsc(Permission::getId))
                .stream().map(p -> {
                    PermissionVO vo = new PermissionVO();
                    vo.setId(p.getId());
                    vo.setPermCode(p.getPermCode());
                    vo.setPermName(p.getPermName());
                    vo.setPermType(p.getPermType());
                    vo.setParentId(p.getParentId());
                    vo.setStatus(p.getStatus());
                    return vo;
                }).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignPermissions(Long roleId, List<Long> permIds) {
        if (roleId == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "角色不存在");
        }
        rolePermissionMapper.delete(new LambdaQueryWrapper<RolePermission>().eq(RolePermission::getRoleId, roleId));
        if (permIds != null) {
            for (Long permId : permIds) {
                RolePermission link = new RolePermission();
                link.setRoleId(roleId);
                link.setPermId(permId);
                rolePermissionMapper.insert(link);
            }
        }
    }

    private RoleVO toVo(Role role) {
        RoleVO vo = new RoleVO();
        vo.setId(role.getId());
        vo.setRoleCode(role.getRoleCode());
        vo.setRoleName(role.getRoleName());
        vo.setDataScope(role.getDataScope());
        vo.setStatus(role.getStatus());
        vo.setCreateTime(role.getCreateTime());
        vo.setPermCodes(listPermCodes(role.getId()));
        return vo;
    }

    private List<String> listPermCodes(Long roleId) {
        List<RolePermission> links = rolePermissionMapper.selectList(
                new LambdaQueryWrapper<RolePermission>().eq(RolePermission::getRoleId, roleId));
        if (links.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> permIds = links.stream().map(RolePermission::getPermId).collect(Collectors.toList());
        return permissionMapper.selectByIds(permIds).stream()
                .filter(p -> p.getStatus() != null && p.getStatus() == 1)
                .map(Permission::getPermCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }
}
