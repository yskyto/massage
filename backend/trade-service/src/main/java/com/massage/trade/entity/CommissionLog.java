package com.massage.trade.entity;

import com.massage.common.entity.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 分佣流水（massage_trade.t_commission_log）
 * 服务完成即自动分账：平台佣金 = 实付×(1-技师比例)，技师净得 = 实付×比例。
 * agent_amount 预留：代理商两级分佣在 F2 代理商端接入后填充。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_commission_log")
public class CommissionLog extends BaseEntity {

    /** 订单 ID */
    private Long orderId;

    /** 用户 ID */
    private Long userId;

    /** 技师 ID */
    private Long technicianId;

    /** 技师分成比例（70.00 = 技师拿 70%） */
    private BigDecimal commissionRatio;

    /** 平台佣金（实付×(1-比例)） */
    private BigDecimal platformAmount;

    /** 技师净得（实付×比例） */
    private BigDecimal technicianAmount;

    /** 代理商分成（预留，F2 接入） */
    private BigDecimal agentAmount;

    /** 状态：1 有效 0 冲正 */
    private Integer status;

    /** 备注 */
    private String remark;
}
