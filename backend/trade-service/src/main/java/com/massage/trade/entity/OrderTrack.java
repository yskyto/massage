package com.massage.trade.entity;

import com.massage.common.entity.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单技师轨迹点（massage_trade.t_order_track）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_order_track")
public class OrderTrack extends BaseEntity {

    /** 订单 ID */
    private Long orderId;

    /** 技师 ID */
    private Long technicianId;

    /** 纬度 */
    private BigDecimal lat;

    /** 经度 */
    private BigDecimal lng;

    /** 上报时间 */
    private LocalDateTime reportTime;
}
