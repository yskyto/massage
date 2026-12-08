package com.massage.admin.controller;

import com.massage.admin.auth.AdminSessionContext;
import com.massage.admin.auth.RequirePerm;
import com.massage.admin.dto.AdminSessionDTO;
import com.massage.admin.service.AdminOrgService;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import com.massage.user.api.dto.AdminUserPageReq;
import com.massage.user.api.dto.AdminUserStatusReq;
import com.massage.user.api.dto.UserAdminDetailDTO;
import com.massage.user.api.dto.UserPageResult;
import com.massage.user.api.UserFeignFacade;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端用户（C 端用户数据在 user-service 领域，本服务聚合 + 鉴权）
 */
@RestController
@RequestMapping("/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private static final String PERM_USER_LIST = "user:list";
    private static final String PERM_USER_DETAIL = "user:detail";
    private static final String PERM_USER_STATUS = "user:status";

    private final AdminOrgService adminOrgService;
    private final UserFeignFacade userFeignFacade;

    /** 用户分页（user:list；数据范围随会话组织树解析，按可见城市集合过滤） */
    @RequirePerm(PERM_USER_LIST)
    @GetMapping
    public MassageResult<UserPageResult> pageUsers(
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size,
            @RequestParam(value = "phone", required = false) String phone) {
        AdminSessionDTO session = AdminSessionContext.get();
        AdminUserPageReq req = new AdminUserPageReq();
        req.setPage(page);
        req.setSize(size);
        req.setPhone(phone);
        // 标准数据权限：按角色 data_scope + 账号组织树解析可见城市集合（null=全部，空=无可见）
        List<String> visibleCities = adminOrgService.findVisibleCityCodes(session.getDataScope(), session.getOrgId());
        req.setCityCodes(visibleCities);
        // 兼容旧字段透传
        req.setDataScope(session.getDataScope());
        req.setCityCode(session.getCityCode());
        return userFeignFacade.pageUsers(req);
    }

    /** 用户详情（user:detail；含地址列表） */
    @RequirePerm(PERM_USER_DETAIL)
    @GetMapping("/{id}")
    public MassageResult<UserAdminDetailDTO> getUserDetail(@PathVariable("id") Long id) {
        AdminSessionDTO session = AdminSessionContext.get();
        MassageResult<UserAdminDetailDTO> result = userFeignFacade.getAdminUserDetail(id);
        if (!result.isSuccess() || result.getData() == null) {
            throw new BusinessException(MassageResultCode.USER_NOT_FOUND);
        }
        // 数据权限：可见城市集合非 null（非"全部数据"角色）时，用户城市必须命中，否则视为越权
        List<String> visibleCities = adminOrgService.findVisibleCityCodes(session.getDataScope(), session.getOrgId());
        UserAdminDetailDTO user = result.getData();
        if (visibleCities != null && (user.getCityCode() == null || !visibleCities.contains(user.getCityCode()))) {
            throw new BusinessException(MassageResultCode.FORBIDDEN);
        }
        return result;
    }

    /** 用户状态变更：1 正常 / 0 禁用（user:status） */
    @RequirePerm(PERM_USER_STATUS)
    @PostMapping("/{id}/status")
    public MassageResult<Void> updateUserStatus(
            @PathVariable("id") Long id,
            @RequestBody AdminUserStatusReq req) {
        if (req == null || (req.getStatus() != null && req.getStatus() != 0 && req.getStatus() != 1)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return userFeignFacade.updateUserStatus(id, req);
    }
}
