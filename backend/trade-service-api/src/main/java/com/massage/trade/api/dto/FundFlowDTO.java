package com.massage.trade.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 资金流水 DTO（担保交易审计）
 * flowType：1 支付冻结 2 完成解冻 3 取消退款 4 超时退款 5 违约金
 */
@Data
public class FundFlowDTO implements Serializable {

    private Long id;

    /** 订单 ID */
    private Long orderId;

    /** 用户 ID */
    private Long userId;

    /** 技师 ID */
    private Long technicianId;

    /** 流水类型：1支付冻结 2完成解冻 3取消退款 4超时退款 5违约金 */
    private Integer flowType;

    /** 金额（元） */
    private BigDecimal amount;

    /** 订单剩余冻结资金快照 */
    private BigDecimal balance;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;
}
