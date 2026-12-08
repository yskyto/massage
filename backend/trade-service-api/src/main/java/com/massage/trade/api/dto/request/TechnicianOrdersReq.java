package com.massage.trade.api.dto.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 技师维度订单查询（技师端工作台）：
 * statusGroup: pending 待接单 / processing 进行中 / history 历史（含待评价与已完成）
 */
@Data
public class TechnicianOrdersReq implements Serializable {

    /** 技师 ID（内部 RPC 由聚合层透传） */
    private Long technicianId;

    /** 分组：pending / processing / history */
    private String statusGroup;

    private Integer page;

    private Integer size;
}
