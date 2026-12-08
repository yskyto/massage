package com.massage.technician.api.vo.response;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 服务项目 DTO
 */
@Data
public class ServiceItemDTO implements Serializable {

    private Long id;

    /** 分类 ID */
    private Long categoryId;

    /** 分类名（冗余展示） */
    private String categoryName;

    /** 项目名 */
    private String name;

    /** 时长（分钟） */
    private Integer durationMin;

    /** 价格（元） */
    private BigDecimal price;

    /** 项目介绍 */
    private String introduce;

    /** 1上架 0下架 */
    private Integer status;
}
