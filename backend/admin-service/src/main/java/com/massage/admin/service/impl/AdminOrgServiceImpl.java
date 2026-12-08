package com.massage.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.admin.entity.AdminUser;
import com.massage.admin.entity.SysOrg;
import com.massage.admin.mapper.AdminUserMapper;
import com.massage.admin.mapper.SysOrgMapper;
import com.massage.admin.service.AdminOrgService;
import com.massage.admin.service.vo.OrgNodeVO;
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
import java.util.stream.Collectors;

/**
 * 组织结构服务实现：树形组织（总部/大区/城市/片区）+ 数据权限可见城市解析。
 */
@Service
@RequiredArgsConstructor
public class AdminOrgServiceImpl implements AdminOrgService {

    private final SysOrgMapper sysOrgMapper;
    private final AdminUserMapper adminUserMapper;

    @Override
    public List<OrgNodeVO> tree() {
        return buildTree(null);
    }

    @Override
    public List<OrgNodeVO> treeEnabled() {
        return buildTree(1);
    }

    @Override
    public OrgNodeVO get(Long id) {
        if (id == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        SysOrg org = sysOrgMapper.selectById(id);
        if (org == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "组织不存在");
        }
        return toVo(org);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrgNodeVO create(OrgNodeVO req) {
        validate(req);
        SysOrg org = new SysOrg();
        apply(org, req);
        if (req.getParentId() != null && req.getParentId() != 0) {
            requireOrg(req.getParentId());
        }
        Long exists = sysOrgMapper.selectCount(
                new LambdaQueryWrapper<SysOrg>().eq(SysOrg::getOrgCode, org.getOrgCode()));
        if (exists != null && exists > 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "组织编码已存在");
        }
        sysOrgMapper.insert(org);
        return toVo(org);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrgNodeVO update(Long id, OrgNodeVO req) {
        if (id == null || req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        SysOrg org = sysOrgMapper.selectById(id);
        if (org == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "组织不存在");
        }
        if (StringUtils.hasText(req.getOrgCode()) && !req.getOrgCode().equals(org.getOrgCode())) {
            Long exists = sysOrgMapper.selectCount(
                    new LambdaQueryWrapper<SysOrg>().eq(SysOrg::getOrgCode, req.getOrgCode().trim()));
            if (exists != null && exists > 0) {
                throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "组织编码已存在");
            }
        }
        if (req.getParentId() != null && req.getParentId() != 0) {
            if (Objects.equals(req.getParentId(), id)) {
                throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "父组织不能是自己");
            }
            requireOrg(req.getParentId());
        }
        apply(org, req);
        sysOrgMapper.updateById(org);
        return toVo(org);
    }

    @Override
    public void updateStatus(Long id, Integer status) {
        if (id == null || status == null || (status != 0 && status != 1)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        SysOrg org = requireOrg(id);
        org.setStatus(status);
        sysOrgMapper.updateById(org);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (id == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        requireOrg(id);
        Long children = sysOrgMapper.selectCount(
                new LambdaQueryWrapper<SysOrg>().eq(SysOrg::getParentId, id));
        if (children != null && children > 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "存在子组织，请先删除子组织");
        }
        Long users = adminUserMapper.selectCount(
                new LambdaQueryWrapper<AdminUser>().eq(AdminUser::getOrgId, id));
        if (users != null && users > 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "组织下已挂账号，请先调整账号归属");
        }
        sysOrgMapper.deleteById(id);
    }

    @Override
    public List<String> findVisibleCityCodes(Integer dataScope, Long orgId) {
        Integer scope = dataScope == null ? 0 : dataScope;
        if (scope == 0) {
            return null; // 全部数据
        }
        if (scope == 3) {
            return Collections.emptyList(); // 仅本人：用户列表无可视数据
        }
        List<SysOrg> all = sysOrgMapper.selectList(
                new LambdaQueryWrapper<SysOrg>().eq(SysOrg::getIsDeleted, 0));
        Map<Long, List<SysOrg>> byParent = all.stream()
                .collect(Collectors.groupingBy(o -> o.getParentId() == null ? 0L : o.getParentId()));
        List<String> codes = new ArrayList<>();
        if (scope == 1) {
            // 本组织及子组织
            collectCityCodes(orgId, all, byParent, codes, true);
        } else {
            // 2 仅本组织
            collectCityCodes(orgId, all, byParent, codes, false);
        }
        return codes;
    }

    @Override
    public String getOrgName(Long orgId) {
        if (orgId == null) {
            return null;
        }
        SysOrg org = sysOrgMapper.selectById(orgId);
        return org == null ? null : org.getOrgName();
    }

    /** 收集节点及其子树（含自己）的城市编码 */
    private void collectCityCodes(Long orgId, List<SysOrg> all, Map<Long, List<SysOrg>> byParent,
                                  List<String> codes, boolean recursive) {
        SysOrg current = all.stream().filter(o -> Objects.equals(o.getId(), orgId)).findFirst().orElse(null);
        if (current == null) {
            return;
        }
        if (StringUtils.hasText(current.getCityCode())) {
            codes.add(current.getCityCode());
        }
        if (recursive) {
            List<SysOrg> children = byParent.getOrDefault(current.getId(), Collections.emptyList());
            for (SysOrg child : children) {
                collectCityCodes(child.getId(), all, byParent, codes, true);
            }
        }
    }

    private void validate(OrgNodeVO req) {
        if (req == null || !StringUtils.hasText(req.getOrgCode()) || !StringUtils.hasText(req.getOrgName())
                || req.getOrgType() == null || req.getOrgType() < 1 || req.getOrgType() > 4) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "组织编码/名称/类型必填且类型合法（1-4）");
        }
    }

    private SysOrg requireOrg(Long id) {
        SysOrg org = sysOrgMapper.selectById(id);
        if (org == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "组织不存在");
        }
        return org;
    }

    private void apply(SysOrg org, OrgNodeVO req) {
        if (req.getParentId() != null) {
            org.setParentId(req.getParentId());
        } else {
            org.setParentId(0L);
        }
        if (StringUtils.hasText(req.getOrgCode())) {
            org.setOrgCode(req.getOrgCode().trim());
        }
        if (StringUtils.hasText(req.getOrgName())) {
            org.setOrgName(req.getOrgName().trim());
        }
        if (req.getOrgType() != null) {
            org.setOrgType(req.getOrgType());
        }
        if (req.getCityCode() != null) {
            org.setCityCode(StringUtils.hasText(req.getCityCode()) ? req.getCityCode().trim() : null);
        }
        if (req.getLeader() != null) {
            org.setLeader(StringUtils.hasText(req.getLeader()) ? req.getLeader().trim() : null);
        }
        if (req.getLeaderPhone() != null) {
            org.setLeaderPhone(StringUtils.hasText(req.getLeaderPhone()) ? req.getLeaderPhone().trim() : null);
        }
        if (req.getSort() != null) {
            org.setSort(req.getSort());
        } else {
            org.setSort(0);
        }
    }

    /** 组装树；statusFilter 非空时只保留启用节点 */
    private List<OrgNodeVO> buildTree(Integer statusFilter) {
        LambdaQueryWrapper<SysOrg> wrapper = new LambdaQueryWrapper<SysOrg>()
                .eq(SysOrg::getIsDeleted, 0)
                .orderByAsc(SysOrg::getSort)
                .orderByAsc(SysOrg::getId);
        List<SysOrg> all = sysOrgMapper.selectList(wrapper);
        if (statusFilter != null) {
            all = all.stream().filter(o -> o.getStatus() != null && o.getStatus() == statusFilter)
                    .collect(Collectors.toList());
        }
        Map<Long, List<SysOrg>> byParent = new LinkedHashMap<>();
        for (SysOrg org : all) {
            long pid = org.getParentId() == null ? 0L : org.getParentId();
            byParent.computeIfAbsent(pid, k -> new ArrayList<>()).add(org);
        }
        return buildChildren(0L, all, byParent);
    }

    private List<OrgNodeVO> buildChildren(Long parentId, List<SysOrg> all,
                                          Map<Long, List<SysOrg>> byParent) {
        List<OrgNodeVO> result = new ArrayList<>();
        List<SysOrg> children = byParent.getOrDefault(parentId, Collections.emptyList());
        for (SysOrg org : children) {
            OrgNodeVO vo = toVo(org);
            vo.setChildren(buildChildren(org.getId(), all, byParent));
            result.add(vo);
        }
        return result;
    }

    private OrgNodeVO toVo(SysOrg org) {
        OrgNodeVO vo = new OrgNodeVO();
        vo.setId(org.getId());
        vo.setParentId(org.getParentId());
        vo.setOrgCode(org.getOrgCode());
        vo.setOrgName(org.getOrgName());
        vo.setOrgType(org.getOrgType());
        vo.setCityCode(org.getCityCode());
        vo.setLeader(org.getLeader());
        vo.setLeaderPhone(org.getLeaderPhone());
        vo.setSort(org.getSort());
        vo.setStatus(org.getStatus());
        vo.setCreateTime(org.getCreateTime());
        return vo;
    }
}
