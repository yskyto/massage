package com.massage.technician.api.vo.request;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 技师资料维护请求（简介/技能标签/相册，全量覆盖）
 */
@Data
public class TechnicianProfileReq implements Serializable {

    /** 个人简介 */
    private String introduce;

    /** 技能标签（擅长项目） */
    private List<String> skillTags;

    /** 相册图片 URL（全量覆盖） */
    private List<String> album;

    /** 头像 URL */
    private String avatar;

    /** 富文本个人详情（HTML） */
    private String detailRich;

    /** 籍贯（省/市，如：河南南阳） */
    private String province;

    /** 民族（如：汉） */
    private String ethnicity;

    /** 学历（如：大专/高中） */
    private String education;

    /** 身高(cm) */
    private Integer heightCm;

    /** 体重(kg) */
    private Integer weightKg;

    /** 佣金比例（平台抽佣 %，管理端配置；如 70 表示平台抽 30% / 技师得 70%） */
    private BigDecimal commissionRatio;
}
