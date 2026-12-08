package com.massage.technician.api.vo.response;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 信用分详情
 */
@Data
public class TechnicianCreditDTO implements Serializable {

    /** 当前信用分（满分100） */
    private Integer creditScore;

    /** 扣分明细 */
    private List<CreditLogDTO> logs;
}
