package com.massage.ops.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券模板 DTO（管理端配置 + C 端领券中心）
 */
@Data
public class CouponTemplateDTO implements Serializable {

    private Long id;

    /** 券名称 */
    private String name;

    /** 类型：1 新人券 2 满减券 3 折扣券 */
    private Integer couponType;

    /** 面额（元）或折扣率（0-1，type=3 时） */
    private BigDecimal value;

    /** 满减门槛（元），0=无门槛 */
    private BigDecimal threshold;

    /** 发放总量，0=不限 */
    private Integer totalCount;

    /** 每人限领 */
    private Integer perUserLimit;

    /** 有效期开始 */
    private LocalDateTime validFrom;

    /** 有效期结束 */
    private LocalDateTime validTo;

    /** 状态：0 停用 1 启用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 已领取数量（统计用） */
    private Long claimedCount;
}
