package com.massage.trade.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 管理端订单分页结果
 */
@Data
public class AdminOrderPageResult implements Serializable {

    private Long total;

    private List<OrderDTO> list;
}
