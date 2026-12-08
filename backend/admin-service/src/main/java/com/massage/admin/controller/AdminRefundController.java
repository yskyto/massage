package com.massage.admin.controller;

import com.massage.admin.auth.AdminSessionContext;
import com.massage.admin.auth.RequirePerm;
import com.massage.admin.dto.AdminSessionDTO;
import com.massage.common.result.MassageResult;
import com.massage.trade.api.TradeFeignFacade;
import com.massage.trade.api.dto.RefundApplicationDTO;
import com.massage.trade.api.dto.RefundPageResult;
import com.massage.trade.api.dto.request.RefundAuditReq;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端退款审核（D3）：退款单列表 + 平台审核（通过 → 售后退款流水 + 分佣冲正 + 订单已退款）。
 * 审核人身份取自 RBAC 会话；退款审核为总部财务/运营职能，不按城市做数据权限过滤。
 */
@RestController
@RequestMapping("/admin/refund")
@RequiredArgsConstructor
public class AdminRefundController {

    private static final String PERM_REFUND_LIST = "refund:list";
    private static final String PERM_REFUND_AUDIT = "refund:audit";

    private final TradeFeignFacade tradeFeignFacade;

    /** 退款单分页（status 0待审核 1已同意 2已驳回） */
    @RequirePerm(PERM_REFUND_LIST)
    @GetMapping("/list")
    public MassageResult<RefundPageResult> pageRefunds(
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size) {
        return tradeFeignFacade.pageRefunds(status, page, size);
    }

    /** 平台审核：approve / reject（审核人由 RBAC 会话注入，防伪造） */
    @RequirePerm(PERM_REFUND_AUDIT)
    @PostMapping("/{id}/audit")
    public MassageResult<RefundApplicationDTO> audit(@PathVariable("id") Long id, @RequestBody RefundAuditReq req) {
        AdminSessionDTO session = AdminSessionContext.get();
        RefundAuditReq withAuditor = new RefundAuditReq();
        withAuditor.setAction(req.getAction());
        withAuditor.setAuditRemark(req.getAuditRemark());
        withAuditor.setAuditorId(session.getAdminUserId());
        withAuditor.setAuditorName(session.getRealName() != null ? session.getRealName() : session.getUsername());
        return tradeFeignFacade.refundAudit(id, withAuditor);
    }
}
