package com.massage.ops.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户优惠券 DTO（C 端我的券/下单选券）
 */
@Data
public class UserCouponDTO implements Serializable {

    private Long id;

    private Long templateId;

    /** 用户 ID */
    private Long userId;

    /** 券名称 */
    private String name;

    /** 类型：1 新人券 2 满减券 3 折扣券 */
    private Integer couponType;

    /** 面额（元）或折扣率 */
    private BigDecimal value;

    /** 满减门槛 */
    private BigDecimal threshold;

    private LocalDateTime validFrom;

    private LocalDateTime validTo;

    /** 状态：0 未用 1 已用 2 过期 */
    private Integer status;

    /** 占用订单 ID */
    private Long usedOrderId;

    private LocalDateTime usedTime;
}
