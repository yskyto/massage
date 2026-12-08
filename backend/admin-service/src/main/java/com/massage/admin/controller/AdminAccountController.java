package com.massage.admin.controller;

import com.massage.admin.auth.RequirePerm;
import com.massage.admin.service.AdminAccountService;
import com.massage.admin.service.vo.AccountPageResult;
import com.massage.admin.service.vo.AdminAccountCreateReq;
import com.massage.admin.service.vo.AdminAccountUpdateReq;
import com.massage.admin.service.vo.AdminAccountVO;
import com.massage.common.result.MassageResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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

/**
 * 管理端账号管理（admin-service 领域，massage_admin 库）：账号 CRUD、角色绑定、启停、重置密码。
 * 仅平台运营（account:list 权限）可操作。
 */
@RestController
@RequestMapping("/admin/accounts")
@RequiredArgsConstructor
public class AdminAccountController {

    private static final String PERM_ACCOUNT_LIST = "account:list";

    private final AdminAccountService adminAccountService;

    /** 账号分页 */
    @RequirePerm(PERM_ACCOUNT_LIST)
    @GetMapping
    public MassageResult<AccountPageResult> pageAccounts(
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size,
            @RequestParam(value = "keyword", required = false) String keyword) {
        return MassageResult.success(adminAccountService.page(page, size, keyword));
    }

    /** 创建账号（绑定角色） */
    @RequirePerm(PERM_ACCOUNT_LIST)
    @PostMapping
    public MassageResult<AdminAccountVO> createAccount(@RequestBody @Valid AdminAccountCreateReq req) {
        return MassageResult.success(adminAccountService.create(req));
    }

    /** 编辑账号（重绑角色） */
    @RequirePerm(PERM_ACCOUNT_LIST)
    @PutMapping("/{id}")
    public MassageResult<AdminAccountVO> updateAccount(
            @PathVariable("id") Long id,
            @RequestBody @Valid AdminAccountUpdateReq req) {
        return MassageResult.success(adminAccountService.update(id, req));
    }

    /** 启用 / 禁用账号 */
    @RequirePerm(PERM_ACCOUNT_LIST)
    @PutMapping("/{id}/status")
    public MassageResult<Void> updateAccountStatus(
            @PathVariable("id") Long id,
            @RequestBody @Valid StatusReq req) {
        adminAccountService.updateStatus(id, req.getStatus());
        return MassageResult.success(null);
    }

    /** 重置密码 */
    @RequirePerm(PERM_ACCOUNT_LIST)
    @PostMapping("/{id}/reset-password")
    public MassageResult<Void> resetPassword(
            @PathVariable("id") Long id,
            @RequestBody @Valid ResetPasswordReq req) {
        adminAccountService.resetPassword(id, req.getNewPassword());
        return MassageResult.success(null);
    }

    @Data
    public static class StatusReq implements Serializable {
        @NotNull(message = "状态不能为空")
        private Integer status;
    }

    @Data
    public static class ResetPasswordReq implements Serializable {
        @NotBlank(message = "新密码不能为空")
        private String newPassword;
    }
}
