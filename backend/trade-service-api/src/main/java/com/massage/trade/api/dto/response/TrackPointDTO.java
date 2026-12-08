package com.massage.trade.api.dto.response;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 轨迹点（订单执行中技师位置）
 */
@Data
public class TrackPointDTO implements Serializable {

    /** 纬度 */
    private Double lat;

    /** 经度 */
    private Double lng;

    /** 上报时间 */
    private LocalDateTime reportTime;
}
