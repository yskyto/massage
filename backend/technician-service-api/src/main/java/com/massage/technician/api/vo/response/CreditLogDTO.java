package com.massage.technician.api.vo.response;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 信用分流水
 */
@Data
public class CreditLogDTO implements Serializable {

    private Long id;

    /** 变动分（扣分为负） */
    private Integer changeScore;

    /** 原因：拒单/差评/投诉/爽约 */
    private String reason;

    /** 业务类型：REJECT/COMPLAINT/NO_SHOW/INIT */
    private String bizType;

    private LocalDateTime createTime;
}
