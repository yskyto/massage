package com.massage.trade.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 对账结果（D4）：资金守恒校验 + 微信对账（mock 占位，最后统一订阅）
 *
 * 资金守恒等式：Σ冻结(1) = Σ解冻(2) + Σ取消退款(3) + Σ超时退款(4) + Σ违约金(5) + Σ售后退款(6)
 */
@Data
public class ReconcileResultDTO implements Serializable {

    /** 是否平衡 */
    private boolean balanced;

    /** 冻结总额 */
    private BigDecimal frozenAmount;

    /** 支出合计（解冻+各类退款+违约金） */
    private BigDecimal outflowAmount;

    /** 差额（frozen - outflow） */
    private BigDecimal diffAmount;

    /** 微信支付对账（mock：差异 0） */
    private WechatReconcileDTO wechat;

    /** 明细项 */
    private List<String> items = new ArrayList<>();

    @Data
    public static class WechatReconcileDTO implements Serializable {
        private boolean matched;
        private String fileDate;
        private String remark;
    }
}
