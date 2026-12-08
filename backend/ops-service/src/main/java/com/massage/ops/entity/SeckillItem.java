package com.massage.ops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 限时秒杀配置项（massage_ops.t_seckill_item）：首页"限时特惠"数据源
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_seckill_item")
public class SeckillItem extends BaseEntity {

    /** 关联服务项目 ID（技师域 t_service_item） */
    private Long itemId;

    /** 项目名称（冗余） */
    private String itemName;

    /** 分类 ID（冗余） */
    private Long categoryId;

    /** 分类名称（冗余） */
    private String categoryName;

    /** 原价（划线价） */
    private BigDecimal originalPrice;

    /** 秒杀价 */
    private BigDecimal salePrice;

    /** 角标文案：限时秒杀 / 今日主推 */
    private String tagText;

    /** 服务时长（分钟） */
    private Integer durationMin;

    /** 展示图 URL */
    private String imageUrl;

    /** 秒杀截止时间 */
    private LocalDateTime endTime;

    /** 展示顺序（小在前） */
    private Integer sort;

    /** 1 上架 0 下架 */
    private Integer status;
}
