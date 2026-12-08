package com.massage.trade.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * BI 看板城市热力点（F1）：按 city_code 聚合订单量 + GMV。
 * cityName 由 admin-service 经省市区县字典补充。
 */
@Data
public class CityHeatDTO implements Serializable {

    private String cityCode;
    private String cityName;
    private Long orderCount;
    private BigDecimal gmv;
}
