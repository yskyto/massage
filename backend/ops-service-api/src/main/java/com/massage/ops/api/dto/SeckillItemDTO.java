package com.massage.ops.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 限时秒杀配置项（首页"限时特惠"横滑数据源）
 * 每个配置项指向一个服务项目（item_id），带独立的秒杀价/标签/截止时间
 */
@Data
public class SeckillItemDTO implements Serializable {

    private Long id;

    /** 关联服务项目 ID（技师域 t_service_item） */
    private Long itemId;

    /** 项目名称（冗余，C 端直接展示） */
    private String itemName;

    /** 分类 ID（冗余） */
    private Long categoryId;

    /** 分类名称（冗余，如：泰式SPA） */
    private String categoryName;

    /** 原价（划线价） */
    private BigDecimal originalPrice;

    /** 秒杀价 */
    private BigDecimal salePrice;

    /** 角标文案，如：限时秒杀 / 今日主推 */
    private String tagText;

    /** 服务时长（分钟） */
    private Integer durationMin;

    /** 展示图 URL */
    private String imageUrl;

    /** 秒杀截止时间（C 端倒计时依据） */
    private LocalDateTime endTime;

    /** 展示顺序（小在前） */
    private Integer sort;

    /** 1 上架 0 下架 */
    private Integer status;

    private LocalDateTime createTime;
}
