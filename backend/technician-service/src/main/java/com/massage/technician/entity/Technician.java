package com.massage.technician.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 技师主表（t_technician）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_technician")
public class Technician extends BaseEntity {

    /** 手机号（入驻身份标识，唯一） */
    private String phone;

    /** 技师昵称 */
    private String nickname;

    /** 头像 URL */
    private String avatar;

    /** 真实姓名 */
    private String realName;

    /** 身份证 hash，不存明文 */
    private String idCardHash;

    /** 健康证材料 URL */
    private String healthCertUrl;

    /** 技能标签，逗号分隔：推拿,精油SPA */
    private String skillTags;

    /** 个人简介 */
    private String introduce;

    /** 富文本个人详情（HTML，服务内容/经验/资质说明） */
    private String detailRich;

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

    /** 0待审核 1正常接单 2暂停接单 3封禁 4驳回待修改 */
    private Integer status;

    /** 信用分，满分 100 */
    private Integer creditScore;

    /** 评价平均分 */
    private BigDecimal avgScore;

    /** 90日订单量 */
    private Integer orderCount;

    /** 评价数 */
    private Integer reviewCount;

    /** 点赞数 */
    private Integer likeCount;

    /** 接单率 */
    private BigDecimal orderAcceptRate;

    /** 拒单次数 */
    private Integer rejectOrderCnt;

    /** 技师佣金比例（如 70.00 = 拿 70%） */
    private BigDecimal commissionRatio;

    /** 在线状态：0离线 1空闲 2服务中 */
    private Integer onlineStatus;

    /** 挂靠门店 ID（空 = 个人入驻技师） */
    private Long storeId;
}
