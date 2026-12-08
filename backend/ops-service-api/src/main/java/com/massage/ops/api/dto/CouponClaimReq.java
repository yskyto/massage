package com.massage.ops.api.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 领取优惠券入参（userId 由 BFF 登录态注入）
 */
@Data
public class CouponClaimReq implements Serializable {

    private Long userId;
}
