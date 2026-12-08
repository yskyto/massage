package com.massage.trade.api.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 技师评价 DTO（t_review 快照：匿名评价时消费方隐藏用户昵称/头像）
 */
@Data
public class ReviewDTO {

    private Long id;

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

    /** 评价图片 URL 列表 */
    private List<String> imgUrls;

    /** 是否匿名：0 否 1 是 */
    private Integer isAnonymous;

    private LocalDateTime createTime;
}
