package com.massage.trade.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 财务汇总（D4）：平台营收 + 技师结算 + 订单/退款统计
 */
@Data
public class FinanceSummaryDTO implements Serializable {

    /** 平台佣金收入（分佣 platform_amount 合计） */
    private BigDecimal platformIncome;

    /** 技师结算池合计（分佣 technician_amount，仅有效） */
    private BigDecimal technicianSettled;

    /** 代理商分成（预留，F2 接入后填充） */
    private BigDecimal agentIncome;

    /** 订单总数（未删除） */
    private Long orderCount;

    /** 已完成订单数（7/8/11） */
    private Long finishedOrderCount;

    /** 已支付总额（pay_amount 合计） */
    private BigDecimal paidAmount;

    /** 退款总额（取消退款+超时退款+售后退款） */
    private BigDecimal refundAmount;

    /** 违约金合计（平台扣留） */
    private BigDecimal penaltyAmount;

    /** 冻结总额（支付担保） */
    private BigDecimal frozenAmount;

    /** 解冻总额（服务完成转结算） */
    private BigDecimal unfrozenAmount;
}
