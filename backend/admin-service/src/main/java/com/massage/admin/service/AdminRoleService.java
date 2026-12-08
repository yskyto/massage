package com.massage.admin.service;

import com.massage.admin.service.vo.PermissionVO;
import com.massage.admin.service.vo.RoleCreateReq;
import com.massage.admin.service.vo.RolePageResult;
import com.massage.admin.service.vo.RoleUpdateReq;
import com.massage.admin.service.vo.RoleVO;

import java.util.List;

/**
 * 管理端角色服务（massage_admin.t_role + t_permission）：角色 CRUD、权限点、角色-权限分配。
 */
public interface AdminRoleService {

    /** 角色分页 */
    RolePageResult page(Integer page, Integer size, String keyword);

    /** 全部启用角色（账号编辑弹窗下拉） */
    List<RoleVO> listAllEnabled();

    /** 创建角色 */
    RoleVO create(RoleCreateReq req);

    /** 编辑角色 */
    RoleVO update(Long id, RoleUpdateReq req);

    /** 启用 / 停用角色 */
    void updateStatus(Long id, Integer status);

    /** 权限点列表（权限配置页勾选） */
    List<PermissionVO> listPermissions();

    /** 角色-权限分配：全量替换（删除旧关联，插入新关联） */
    void assignPermissions(Long roleId, List<Long> permIds);
}
