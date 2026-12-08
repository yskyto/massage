package com.massage.trade.api.dto.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 支付成功确认请求（模拟微信支付回调；D 阶段接入微信支付后由回调处理器调用）
 */
@Data
public class PayAckReq implements Serializable {

    /** 第三方支付单号（微信） */
    private String transactionNo;
}
