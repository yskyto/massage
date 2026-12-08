package com.massage.ops.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券 DTO（对外暴露）
 */
@Data
public class CouponDTO implements Serializable {

    private Long id;

    /** 优惠券名称 */
    private String name;

    /** 类型：1 新人券 2 满减券 3 折扣券 */
    private Integer type;

    /** 面额（元）或折扣率（0-1，type=3 时） */
    private BigDecimal value;

    /** 满减门槛（元），无门槛为 0 */
    private BigDecimal threshold;

    /** 状态：0 停用 1 启用 */
    private Integer status;

    /** 有效期开始 */
    private LocalDateTime validFrom;

    /** 有效期结束 */
    private LocalDateTime validTo;
}
