package com.massage.trade.entity;

import com.massage.common.entity.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 订单履约流水（massage_trade.t_order_fulfill_log）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_order_fulfill_log")
public class OrderFulfillLog extends BaseEntity {

    /** 订单 ID */
    private Long orderId;

    /** 事件类型：accept、depart、arrive、start_service、finish_service */
    private String eventType;

    /** 事件描述 */
    private String eventDesc;

    /** 事件时间 */
    private LocalDateTime eventTime;

    /** 上报技师 ID */
    private Long technicianId;
}
