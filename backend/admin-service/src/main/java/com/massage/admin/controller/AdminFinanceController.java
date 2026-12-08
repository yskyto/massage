package com.massage.admin.controller;

import com.massage.admin.auth.RequirePerm;
import com.massage.common.result.MassageResult;
import com.massage.trade.api.TradeFeignFacade;
import com.massage.trade.api.dto.FinanceSummaryDTO;
import com.massage.trade.api.dto.ReconcileResultDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端财务结算（D4）：平台营收汇总 + 资金守恒对账（数据在 trade-service，本服务聚合 + RBAC 鉴权）。
 * finance:list 为财务结算查看权限（角色超管/客服已授权）。
 */
@RestController
@RequestMapping("/admin/finance")
@RequiredArgsConstructor
public class AdminFinanceController {

    private static final String PERM_FINANCE_LIST = "finance:list";

    private final TradeFeignFacade tradeFeignFacade;

    /** 财务汇总 */
    @RequirePerm(PERM_FINANCE_LIST)
    @GetMapping("/summary")
    public MassageResult<FinanceSummaryDTO> summary() {
        return tradeFeignFacade.financeSummary();
    }

    /** 资金守恒对账 + 微信对账（mock） */
    @RequirePerm(PERM_FINANCE_LIST)
    @GetMapping("/reconcile")
    public MassageResult<ReconcileResultDTO> reconcile() {
        return tradeFeignFacade.financeReconcile();
    }
}
