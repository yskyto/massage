package com.massage.trade.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款申请单 DTO
 * 状态：0 待审核 1 已同意 2 已驳回 3 已撤销
 */
@Data
public class RefundApplicationDTO implements Serializable {

    private Long id;

    /** 订单 ID */
    private Long orderId;

    /** 订单号（管理端展示用，聚合层填充） */
    private String orderNo;

    /** 申请用户 ID */
    private Long userId;

    /** 技师 ID */
    private Long technicianId;

    /** 申请退款金额 */
    private BigDecimal amount;

    /** 退款理由 */
    private String reason;

    /** 状态：0待审核 1已同意 2已驳回 3已撤销 */
    private Integer status;

    /** 审核人 */
    private String auditName;

    /** 审核时间 */
    private LocalDateTime auditTime;

    /** 审核备注 */
    private String auditRemark;

    /** 创建时间 */
    private LocalDateTime createTime;
}
