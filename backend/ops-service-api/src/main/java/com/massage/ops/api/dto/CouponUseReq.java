package com.massage.ops.api.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 下单占用优惠券入参（userId 由 BFF 注入，orderId 为 trade 订单 ID）
 */
@Data
public class CouponUseReq implements Serializable {

    private Long couponId;

    private Long userId;

    private Long orderId;
}
