package com.massage.trade.api.dto.response;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 价格试算结果（下单确认页展示）
 */
@Data
public class PricePreviewVO implements Serializable {

    /** 服务项目 ID */
    private Long serviceItemId;

    /** 服务项目名称 */
    private String serviceName;

    /** 服务时长（分钟） */
    private Integer durationMin;

    /** 订单总金额（原价） */
    private BigDecimal totalAmount;

    /** 优惠券抵扣金额（E 阶段接入后生效） */
    private BigDecimal couponAmount;

    /** 用户实付金额 */
    private BigDecimal payAmount;
}
