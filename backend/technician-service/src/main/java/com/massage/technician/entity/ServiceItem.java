package com.massage.technician.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 服务项目表（t_service_item）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_service_item")
public class ServiceItem extends BaseEntity {

    /** 分类 ID */
    private Long categoryId;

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
