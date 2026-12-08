package com.massage.trade.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * BI 看板概览汇总（F1）：订单量/GMV 全量 + 今日 + 昨日。
 * 用户数/技师数由 admin-service 从 user/technician 服务聚合，不在本 DTO。
 */
@Data
public class DashboardSummaryDTO implements Serializable {

    private Long orderCountTotal;
    private Long orderCountToday;
    private Long orderCountYesterday;

    private BigDecimal gmvTotal;
    private BigDecimal gmvToday;
    private BigDecimal gmvYesterday;
}
