package com.massage.trade.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 退款单分页结果
 */
@Data
public class RefundPageResult implements Serializable {

    private long total;

    private List<RefundApplicationDTO> list;
}
