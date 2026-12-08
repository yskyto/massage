package com.massage.admin.controller;

import com.massage.admin.auth.RequirePerm;
import com.massage.admin.service.AdminPermissionService;
import com.massage.admin.service.vo.PermissionNodeVO;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 权限管理（权限树：菜单/按钮/接口维护）
 */
@RestController
@RequestMapping("/admin/permissions")
@RequiredArgsConstructor
public class AdminPermissionController {

    /** 菜单权限：进入权限管理模块即可查看 */
    private static final String PERM_PERM = "perm";
    private static final String PERM_PERM_CREATE = "perm:create";
    private static final String PERM_PERM_UPDATE = "perm:update";
    private static final String PERM_PERM_DELETE = "perm:delete";

    private final AdminPermissionService adminPermissionService;

    /** 权限树（全部） */
    @RequirePerm(PERM_PERM)
    @GetMapping("/tree")
    public MassageResult<List<PermissionNodeVO>> tree() {
        return MassageResult.success(adminPermissionService.tree());
    }

    /** 新增权限点 */
    @RequirePerm(PERM_PERM_CREATE)
    @PostMapping
    public MassageResult<PermissionNodeVO> create(@RequestBody PermissionNodeVO req) {
        return MassageResult.success(adminPermissionService.create(req));
    }

    /** 编辑权限点 */
    @RequirePerm(PERM_PERM_UPDATE)
    @PutMapping("/{id}")
    public MassageResult<PermissionNodeVO> update(@PathVariable("id") Long id, @RequestBody PermissionNodeVO req) {
        return MassageResult.success(adminPermissionService.update(id, req));
    }

    /** 启停权限点 */
    @RequirePerm(PERM_PERM_UPDATE)
    @PutMapping("/{id}/status")
    public MassageResult<Void> updateStatus(@PathVariable("id") Long id, @RequestParam("status") Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        adminPermissionService.updateStatus(id, status);
        return MassageResult.success(null);
    }

    /** 删除权限点 */
    @RequirePerm(PERM_PERM_DELETE)
    @DeleteMapping("/{id}")
    public MassageResult<Void> delete(@PathVariable("id") Long id) {
        adminPermissionService.delete(id);
        return MassageResult.success(null);
    }
}
