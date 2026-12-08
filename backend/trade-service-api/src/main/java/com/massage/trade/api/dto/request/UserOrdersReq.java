package com.massage.trade.api.dto.request;

import lombok.Data;

/**
 * 用户订单分页请求（C 端"我的订单"）
 */
@Data
public class UserOrdersReq {

    /** 下单用户 ID */
    private Long userId;

    /** 订单状态（空=全部；0待支付 1待接单 2已接单 3出发 4到达 5服务中 6完成 7待评价 8已完成 9已取消 10退款中 11已退款） */
    private Integer orderStatus;

    private Integer page;

    private Integer size;
}
