package com.massage.ops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户优惠券（massage_ops.t_user_coupon）：用户领取后快照模板信息，下单占用/取消归还
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_user_coupon")
public class UserCoupon extends BaseEntity {

    /** 模板 ID */
    private Long templateId;

    /** 用户 ID（C 端 userId） */
    private Long userId;

    /** 券名称（快照） */
    private String name;

    /** 类型：1 新人券 2 满减券 3 折扣券（快照） */
    private Integer couponType;

    /** 面额（元）或折扣率（快照） */
    private BigDecimal value;

    /** 满减门槛（快照） */
    private BigDecimal threshold;

    /** 有效期开始（快照） */
    private LocalDateTime validFrom;

    /** 有效期结束（快照） */
    private LocalDateTime validTo;

    /** 状态：0 未用 1 已用 2 过期 */
    private Integer status;

    /** 占用订单 ID */
    private Long usedOrderId;

    /** 使用时间 */
    private LocalDateTime usedTime;
}
