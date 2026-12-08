package com.massage.trade.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 管理端订单分页查询条件（admin-service → trade-service 内部 RPC）：
 * cityCodes 为数据权限可见城市集合——null=全部、空=无可见（返回空页）、非空=按集合过滤。
 */
@Data
public class AdminOrderPageReq implements Serializable {

    private Integer page = 1;

    private Integer size = 10;

    /** 订单号模糊查询（可选） */
    private String orderNo;

    /** 订单状态（可选） */
    private Integer orderStatus;

    /** 可见城市编码集合（数据权限收口） */
    private List<String> cityCodes;
}
