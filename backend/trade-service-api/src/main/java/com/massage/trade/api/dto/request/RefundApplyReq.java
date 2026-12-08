package com.massage.trade.api.dto.request;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 退款申请入参（用户端；amount 空 = 全额实付）
 */
@Data
public class RefundApplyReq implements Serializable {

    /** 退款理由 */
    private String reason;

    /** 申请退款金额（可选，默认全额） */
    private BigDecimal amount;

    /** 用户 ID（BFF 注入，防代申请） */
    private Long userId;
}
