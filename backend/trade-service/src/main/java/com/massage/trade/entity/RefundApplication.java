package com.massage.trade.entity;

import com.massage.common.entity.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款申请单（massage_trade.t_refund_application）
 * 状态：0 待审核 1 已同意 2 已驳回 3 已撤销
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_refund_application")
public class RefundApplication extends BaseEntity {

    /** 订单 ID */
    private Long orderId;

    /** 申请用户 ID */
    private Long userId;

    /** 技师 ID */
    private Long technicianId;

    /** 申请退款金额（默认全额实付） */
    private BigDecimal amount;

    /** 退款理由 */
    private String reason;

    /** 状态：0待审核 1已同意 2已驳回 3已撤销 */
    private Integer status;

    /** 审核人 ID */
    private Long auditBy;

    /** 审核人名称 */
    private String auditName;

    /** 审核时间 */
    private LocalDateTime auditTime;

    /** 审核备注 */
    private String auditRemark;
}
