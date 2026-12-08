package com.massage.admin.service;

import com.massage.admin.service.vo.PermissionNodeVO;

import java.util.List;

/**
 * 权限管理服务（massage_admin.t_permission，树形：菜单/按钮/接口）
 */
public interface AdminPermissionService {

    /** 权限树（全部，含停用；权限管理页） */
    List<PermissionNodeVO> tree();

    /** 新增权限点 */
    PermissionNodeVO create(PermissionNodeVO req);

    /** 编辑权限点 */
    PermissionNodeVO update(Long id, PermissionNodeVO req);

    /** 启停 */
    void updateStatus(Long id, Integer status);

    /** 删除（有子权限或已被角色引用则拒绝） */
    void delete(Long id);
}
