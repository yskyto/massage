package com.massage.trade.entity;

import com.massage.common.entity.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 派单流水归档（massage_trade.t_dispatch_log）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_dispatch_log")
public class DispatchLog extends BaseEntity {

    /** 订单 ID */
    private Long orderId;

    /** 派单类型：0 智能派单 1 用户自选 */
    private Integer dispatchType;

    /** 候选技师 ID 列表，逗号分隔 */
    private String candidateTechnicianIds;

    /** 最终接单技师 ID */
    private Long finalTechnicianId;

    /** 派单结果：0 派单中 1 成功 2 超时取消 */
    private Integer dispatchResult;
}
