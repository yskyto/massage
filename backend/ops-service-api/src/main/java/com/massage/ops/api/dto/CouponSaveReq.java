package com.massage.ops.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券模板保存/更新入参（管理端）
 */
@Data
public class CouponSaveReq implements Serializable {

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

    private LocalDateTime validFrom;

    private LocalDateTime validTo;

    /** 状态：0 停用 1 启用（新建时缺省 0） */
    private Integer status;

    private String remark;
}
