package com.massage.trade.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * BI 看板趋势点（F1）：某日订单量 + GMV（支付口径）。
 */
@Data
public class TrendPointDTO implements Serializable {

    private String date;
    private Long orderCount;
    private BigDecimal gmv;
}
