package com.massage.ops.api.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 取消/退款归还优惠券入参（按 used_order_id 找回并置回未用）
 */
@Data
public class CouponReleaseReq implements Serializable {

    private Long orderId;
}
