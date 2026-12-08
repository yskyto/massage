package com.massage.technician.api.vo.response;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 技师信息 DTO（对外暴露，不含身份证号等敏感材料原文）
 */
@Data
public class TechnicianDTO implements Serializable {

    private Long id;

    /** 手机号 */
    private String phone;

    /** 技师昵称 */
    private String nickname;

    /** 头像 URL */
    private String avatar;

    /** 真实姓名 */
    private String realName;

    /** 技能标签（擅长项目），如：中式推拿,精油SPA */
    private List<String> skillTags;

    /** 个人简介 */
    private String introduce;

    /** 归属城市编码 */
    private String cityCode;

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

    /** 挂靠门店 ID */
    private Long storeId;

    /** 挂靠门店名称 */
    private String storeName;

    /** 挂靠门店地址 */
    private String storeAddress;

    /** 富文本个人详情（HTML） */
    private String detailRich;

    /** 状态：0待审核 1正常接单 2暂停接单 3封禁 4驳回待修改 */
    private Integer status;

    /** 信用分（满分100） */
    private Integer creditScore;

    /** 评价平均分 */
    private BigDecimal avgScore;

    /** 90日订单量（首页/列表展示） */
    private Integer orderCount;

    /** 评价数（首页/列表展示） */
    private Integer reviewCount;

    /** 点赞数（首页/列表展示） */
    private Integer likeCount;

    /** 在线状态：0离线 1空闲 2服务中 */
    private Integer onlineStatus;

    /** 技师佣金比例（如 70.00 = 拿 70%） */
    private BigDecimal commissionRatio;

    /** 资质材料列表 */
    private List<QualificationDTO> qualifications;

    /** 相册图片 URL 列表 */
    private List<String> album;

    /** 可接时段 */
    private List<ScheduleDTO> schedule;

    /** 服务项目列表（上架项目，前端按 categoryId 分组展示） */
    private List<ServiceItemDTO> serviceItems;

    /** 资质徽章文案（通过审核的资质类型，如：实名认证/健康证/技能证书） */
    private List<String> qualificationBadges;

    private LocalDateTime createTime;
}
