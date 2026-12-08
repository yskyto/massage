package com.massage.trade.api.dto.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 技师 GPS 坐标上报请求（技师端→trade-service，履途中定时上报）
 */
@Data
public class LocationReportReq implements Serializable {

    /** 上报技师 ID（内部 RPC 透传，服务内校验与订单技师匹配） */
    private Long technicianId;

    /** 纬度（WGS-84，对接地图 SDK 统一坐标） */
    private Double lat;

    /** 经度（WGS-84） */
    private Double lng;
}
