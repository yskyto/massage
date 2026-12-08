package com.massage.trade.api.dto.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 价格试算请求（下单前展示金额；优惠券 E 阶段接入时扩展 couponId）
 */
@Data
public class PricePreviewReq implements Serializable {

    /** 服务项目 ID */
    private Long serviceItemId;

    /** 用户 ID（BFF 登录态注入；带券试算时必须非空） */
    private Long userId;

    /** 优惠券 ID（可选，E1：按券试算优惠） */
    private Long couponId;
}
