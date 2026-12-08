package com.massage.ops.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 优惠券模板分页结果（管理端）
 */
@Data
public class CouponPageResult implements Serializable {

    private Long total;

    private List<CouponTemplateDTO> list;
}
