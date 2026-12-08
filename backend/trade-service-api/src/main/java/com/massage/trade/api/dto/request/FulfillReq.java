package com.massage.trade.api.dto.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 履约节点上报请求（技师端→trade-service）：
 * eventType: accept / depart / arrive / start_service / finish_service
 */
@Data
public class FulfillReq implements Serializable {

    /** 上报技师 ID（内部 RPC 由聚合层透传，服务内校验与订单技师匹配） */
    private Long technicianId;

    /** 事件类型：accept、depart、arrive、start_service、finish_service */
    private String eventType;

    /** 事件描述（可选） */
    private String eventDesc;
}
