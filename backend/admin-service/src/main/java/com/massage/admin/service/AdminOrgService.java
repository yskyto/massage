package com.massage.admin.service;

import com.massage.admin.service.vo.OrgNodeVO;

import java.util.List;

/**
 * 组织结构服务（massage_admin.t_sys_org）
 */
public interface AdminOrgService {

    /** 组织树（全部，含停用；前端组织架构页） */
    List<OrgNodeVO> tree();

    /** 组织树（仅启用；账号绑组织下拉） */
    List<OrgNodeVO> treeEnabled();

    /** 节点详情 */
    OrgNodeVO get(Long id);

    /** 新增组织（父节点校验；org_code 唯一） */
    OrgNodeVO create(OrgNodeVO req);

    /** 编辑组织（编码/类型/城市等） */
    OrgNodeVO update(Long id, OrgNodeVO req);

    /** 启停 */
    void updateStatus(Long id, Integer status);

    /** 删除组织（有子组织或已挂账号则拒绝） */
    void delete(Long id);

    /**
     * 数据权限可见城市编码集合：
     * 0 全部 → null（不过滤）；1 本组织及子组织 → 子树城市；2 仅本组织 → 本节点城市；3 仅本人 → 空列表
     */
    List<String> findVisibleCityCodes(Integer dataScope, Long orgId);

    /** 组织名称（会话透传用） */
    String getOrgName(Long orgId);
}
