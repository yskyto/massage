package com.massage.ops.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 秒杀配置项新增/编辑请求（管理端营销配置）
 */
@Data
public class SeckillSaveReq implements Serializable {

    /** 关联服务项目 ID（必填） */
    private Long itemId;

    /** 项目名称（冗余，管理端展示；C 端展示以服务项目为准） */
    private String itemName;

    /** 分类 ID */
    private Long categoryId;

    /** 分类名称 */
    private String categoryName;

    /** 原价（划线价） */
    private BigDecimal originalPrice;

    /** 秒杀价（必填） */
    private BigDecimal salePrice;

    /** 角标文案，如：限时秒杀 / 今日主推 */
    private String tagText = "限时秒杀";

    /** 服务时长（分钟） */
    private Integer durationMin;

    /** 展示图 URL */
    private String imageUrl;

    /** 秒杀截止时间 */
    private LocalDateTime endTime;

    /** 展示顺序（小在前） */
    private Integer sort = 0;

    /** 1 上架 0 下架 */
    private Integer status = 1;
}
