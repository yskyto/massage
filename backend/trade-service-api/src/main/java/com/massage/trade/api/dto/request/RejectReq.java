package com.massage.trade.api.dto.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 技师拒单请求：
 * 仅待接单订单可拒；自选单仅绑定技师本人可拒，智能派单单仅派单候选技师可拒。
 */
@Data
public class RejectReq implements Serializable {

    /** 拒单技师 ID（内部 RPC 由聚合层透传） */
    private Long technicianId;
}
