package com.massage.admin.controller;

import com.massage.admin.auth.RequirePerm;
import com.massage.admin.service.AdminRoleService;
import com.massage.admin.service.vo.PermAssignReq;
import com.massage.admin.service.vo.PermissionVO;
import com.massage.admin.service.vo.RoleCreateReq;
import com.massage.admin.service.vo.RolePageResult;
import com.massage.admin.service.vo.RoleUpdateReq;
import com.massage.admin.service.vo.RoleVO;
import com.massage.common.result.MassageResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.Serializable;
import java.util.List;

/**
 * 管理端角色与权限配置（admin-service 领域，massage_admin 库）：
 * 角色 CRUD、权限点列表、角色-权限分配（数据权限范围随角色 data_scope 生效）。
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminRoleController {

    private static final String PERM_ROLE_LIST = "role:list";

    private final AdminRoleService adminRoleService;

    /** 角色分页 */
    @RequirePerm(PERM_ROLE_LIST)
    @GetMapping("/roles")
    public MassageResult<RolePageResult> pageRoles(
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size,
            @RequestParam(value = "keyword", required = false) String keyword) {
        return MassageResult.success(adminRoleService.page(page, size, keyword));
    }

    /** 全部启用角色（账号编辑弹窗下拉） */
    @RequirePerm(PERM_ROLE_LIST)
    @GetMapping("/roles/all")
    public MassageResult<List<RoleVO>> listAllRoles() {
        return MassageResult.success(adminRoleService.listAllEnabled());
    }

    /** 权限点列表（权限配置勾选） */
    @RequirePerm(PERM_ROLE_LIST)
    @GetMapping("/permissions")
    public MassageResult<List<PermissionVO>> listPermissions() {
        return MassageResult.success(adminRoleService.listPermissions());
    }

    /** 创建角色 */
    @RequirePerm(PERM_ROLE_LIST)
    @PostMapping("/roles")
    public MassageResult<RoleVO> createRole(@RequestBody @Valid RoleCreateReq req) {
        return MassageResult.success(adminRoleService.create(req));
    }

    /** 编辑角色 */
    @RequirePerm(PERM_ROLE_LIST)
    @PutMapping("/roles/{id}")
    public MassageResult<RoleVO> updateRole(@PathVariable("id") Long id, @RequestBody @Valid RoleUpdateReq req) {
        return MassageResult.success(adminRoleService.update(id, req));
    }

    /** 启用 / 停用角色 */
    @RequirePerm(PERM_ROLE_LIST)
    @PutMapping("/roles/{id}/status")
    public MassageResult<Void> updateRoleStatus(
            @PathVariable("id") Long id,
            @RequestBody @Valid StatusReq req) {
        adminRoleService.updateStatus(id, req.getStatus());
        return MassageResult.success(null);
    }

    /** 角色-权限分配（全量替换） */
    @RequirePerm(PERM_ROLE_LIST)
    @PutMapping("/roles/{id}/permissions")
    public MassageResult<Void> assignPermissions(
            @PathVariable("id") Long id,
            @RequestBody @Valid PermAssignReq req) {
        adminRoleService.assignPermissions(id, req.getPermIds());
        return MassageResult.success(null);
    }

    @Data
    public static class StatusReq implements Serializable {
        @NotNull(message = "状态不能为空")
        private Integer status;
    }
}
