package com.massage.trade.api.dto.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 加钟入参：服务中订单追加时长。
 * 定价由服务端按父单单价（总价/时长）计算，前端不传金额；
 * 发起方归属由 BFF 注入并校验（技师端注入 technicianId，用户端注入 userId）。
 */
@Data
public class ExtendReq implements Serializable {

    /** 追加时长（分钟）：15~180，建议 15 的倍数 */
    private Integer addMinutes;

    /** 发起技师 ID（技师端加钟注入；须与父单技师一致） */
    private Long technicianId;

    /** 发起用户 ID（C 端加钟注入；须与父单用户一致） */
    private Long userId;
}
