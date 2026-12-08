package com.massage.trade.api.dto.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 取消订单请求（用户端→trade-service）
 */
@Data
public class CancelReq implements Serializable {

    /** 下单用户 ID（内部 RPC 透传，服务内校验订单归属） */
    private Long userId;

    /** 取消原因（可选） */
    private String reason;
}
