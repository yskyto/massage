package com.massage.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.admin.entity.Permission;
import com.massage.admin.entity.RolePermission;
import com.massage.admin.mapper.PermissionMapper;
import com.massage.admin.mapper.RolePermissionMapper;
import com.massage.admin.service.AdminPermissionService;
import com.massage.admin.service.vo.PermissionNodeVO;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 权限管理服务实现：权限树（菜单/按钮/接口）维护。
 */
@Service
@RequiredArgsConstructor
public class AdminPermissionServiceImpl implements AdminPermissionService {

    private final PermissionMapper permissionMapper;
    private final RolePermissionMapper rolePermissionMapper;

    @Override
    public List<PermissionNodeVO> tree() {
        LambdaQueryWrapper<Permission> wrapper = new LambdaQueryWrapper<Permission>()
                .eq(Permission::getIsDeleted, 0)
                .orderByAsc(Permission::getSort)
                .orderByAsc(Permission::getId);
        List<Permission> all = permissionMapper.selectList(wrapper);
        Map<Long, List<Permission>> byParent = new LinkedHashMap<>();
        for (Permission p : all) {
            Long pid = p.getParentId();
            byParent.computeIfAbsent(pid == null ? 0L : pid, k -> new ArrayList<>()).add(p);
        }
        return buildChildren(0L, byParent);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PermissionNodeVO create(PermissionNodeVO req) {
        validate(req);
        Permission perm = new Permission();
        apply(perm, req);
        if (req.getParentId() != null && req.getParentId() != 0) {
            requirePerm(req.getParentId());
        }
        Long exists = permissionMapper.selectCount(
                new LambdaQueryWrapper<Permission>().eq(Permission::getPermCode, perm.getPermCode()));
        if (exists != null && exists > 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "权限编码已存在");
        }
        permissionMapper.insert(perm);
        return toVo(perm);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PermissionNodeVO update(Long id, PermissionNodeVO req) {
        if (id == null || req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Permission perm = requirePerm(id);
        if (StringUtils.hasText(req.getPermCode()) && !req.getPermCode().equals(perm.getPermCode())) {
            Long exists = permissionMapper.selectCount(
                    new LambdaQueryWrapper<Permission>().eq(Permission::getPermCode, req.getPermCode().trim()));
            if (exists != null && exists > 0) {
                throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "权限编码已存在");
            }
        }
        if (req.getParentId() != null && req.getParentId() != 0) {
            if (Objects.equals(req.getParentId(), id)) {
                throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "父权限不能是自己");
            }
            requirePerm(req.getParentId());
        }
        apply(perm, req);
        permissionMapper.updateById(perm);
        return toVo(perm);
    }

    @Override
    public void updateStatus(Long id, Integer status) {
        if (id == null || status == null || (status != 0 && status != 1)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Permission perm = requirePerm(id);
        perm.setStatus(status);
        permissionMapper.updateById(perm);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (id == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        requirePerm(id);
        Long children = permissionMapper.selectCount(
                new LambdaQueryWrapper<Permission>().eq(Permission::getParentId, id));
        if (children != null && children > 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "存在子权限，请先删除子权限");
        }
        Long refs = rolePermissionMapper.selectCount(
                new LambdaQueryWrapper<RolePermission>().eq(RolePermission::getPermId, id));
        if (refs != null && refs > 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "权限已被角色引用，请先从角色解绑");
        }
        permissionMapper.deleteById(id);
    }

    private void validate(PermissionNodeVO req) {
        if (req == null || !StringUtils.hasText(req.getPermCode()) || !StringUtils.hasText(req.getPermName())
                || req.getPermType() == null || req.getPermType() < 1 || req.getPermType() > 3) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "权限编码/名称/类型必填且类型合法（1-3）");
        }
    }

    private Permission requirePerm(Long id) {
        Permission perm = permissionMapper.selectById(id);
        if (perm == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "权限不存在");
        }
        return perm;
    }

    private void apply(Permission perm, PermissionNodeVO req) {
        if (StringUtils.hasText(req.getPermCode())) {
            perm.setPermCode(req.getPermCode().trim());
        }
        if (StringUtils.hasText(req.getPermName())) {
            perm.setPermName(req.getPermName().trim());
        }
        if (req.getPermType() != null) {
            perm.setPermType(req.getPermType());
        }
        if (req.getParentId() != null) {
            perm.setParentId(req.getParentId() == 0 ? null : req.getParentId());
        }
        if (req.getPath() != null) {
            perm.setPath(StringUtils.hasText(req.getPath()) ? req.getPath().trim() : null);
        }
        if (req.getIcon() != null) {
            perm.setIcon(StringUtils.hasText(req.getIcon()) ? req.getIcon().trim() : null);
        }
        if (req.getSort() != null) {
            perm.setSort(req.getSort());
        } else {
            perm.setSort(0);
        }
    }

    private List<PermissionNodeVO> buildChildren(Long parentId, Map<Long, List<Permission>> byParent) {
        List<PermissionNodeVO> result = new ArrayList<>();
        for (Permission p : byParent.getOrDefault(parentId, Collections.emptyList())) {
            PermissionNodeVO vo = toVo(p);
            vo.setChildren(buildChildren(p.getId(), byParent));
            result.add(vo);
        }
        return result;
    }

    private PermissionNodeVO toVo(Permission p) {
        PermissionNodeVO vo = new PermissionNodeVO();
        vo.setId(p.getId());
        vo.setPermCode(p.getPermCode());
        vo.setPermName(p.getPermName());
        vo.setPermType(p.getPermType());
        vo.setParentId(p.getParentId());
        vo.setPath(p.getPath());
        vo.setIcon(p.getIcon());
        vo.setSort(p.getSort());
        vo.setStatus(p.getStatus());
        vo.setCreateTime(p.getCreateTime());
        return vo;
    }
}
