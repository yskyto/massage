package com.massage.trade.entity;

import com.massage.common.entity.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 技师评价（massage_trade.t_review）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_review")
public class Review extends BaseEntity {

    /** 订单 ID */
    private Long orderId;

    /** 技师 ID */
    private Long technicianId;

    /** 用户 ID */
    private Long userId;

    /** 星级 1-5 */
    private Integer score;

    /** 评价文字 */
    private String content;

    /** 多张图片逗号分隔 */
    private String imgUrls;

    /** 是否匿名评价：0 否 1 是 */
    private Integer isAnonymous;
}
