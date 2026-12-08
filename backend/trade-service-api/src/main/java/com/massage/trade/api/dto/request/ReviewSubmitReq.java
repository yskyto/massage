package com.massage.trade.api.dto.request;

import lombok.Data;

import java.util.List;

/**
 * 提交评价请求（订单服务完成后待评价 7 → 提交后订单已完成 8）
 */
@Data
public class ReviewSubmitReq {

    /** 下单用户 ID（服务内校验评价归属） */
    private Long userId;

    /** 星级 1-5 */
    private Integer score;

    /** 评价文字（≤500 字） */
    private String content;

    /** 评价图片 URL 列表（≤9 张，本地上传暂代 OSS） */
    private List<String> imgUrls;

    /** 是否匿名：0 公开（默认）/ 1 匿名 */
    private Integer isAnonymous;
}
