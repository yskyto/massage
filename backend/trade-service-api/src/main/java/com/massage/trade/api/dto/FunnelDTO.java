package com.massage.trade.api.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * BI 看板漏斗节点（F1）：下单 → 支付 → 接单 → 完成。
 */
@Data
public class FunnelDTO implements Serializable {

    private String step;
    private String name;
    private Long count;
}
