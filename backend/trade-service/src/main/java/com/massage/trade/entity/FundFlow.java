package com.massage.trade.entity;

import com.massage.common.entity.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 资金流水（massage_trade.t_fund_flow）
 * 担保交易：支付冻结 → 服务完成解冻 / 取消退款，全程留痕可审计。
 * flowType：1 支付冻结 2 完成解冻 3 取消退款 4 超时退款 5 违约金
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_fund_flow")
public class FundFlow extends BaseEntity {

    /** 订单 ID */
    private Long orderId;

    /** 用户 ID */
    private Long userId;

    /** 技师 ID（解冻流水有值，其余可空） */
    private Long technicianId;

    /** 流水类型：1支付冻结 2完成解冻 3取消退款 4超时退款 5违约金 */
    private Integer flowType;

    /** 金额（元） */
    private BigDecimal amount;

    /** 订单剩余冻结资金快照（冻结后=payAmount，解冻/退清=0） */
    private BigDecimal balance;

    /** 状态：1 有效 0 冲正 */
    private Integer status;

    /** 备注 */
    private String remark;
}
