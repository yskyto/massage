package com.massage.technician.api.vo.request;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 技师入驻申请（首次入驻；资质材料一并提交）
 */
@Data
public class TechnicianApplyReq implements Serializable {

    /** 手机号（唯一，入驻身份标识） */
    private String phone;

    /** 技师昵称 */
    private String nickname;

    /** 真实姓名 */
    private String realName;

    /** 身份证号（服务端存哈希） */
    private String idCard;

    /** 健康证材料 URL（冗余，便于首页快速展示；明细以 qualifications 为准） */
    private String healthCertUrl;

    /** 技能标签，如：中式推拿,精油SPA */
    private List<String> skillTags;

    /** 个人简介 */
    private String introduce;

    /** 归属城市编码（如 411300 南阳） */
    private String cityCode;

    /** 头像 URL */
    private String avatar;

    /** 挂靠门店 ID（空 = 个人入驻技师，不挂靠门店） */
    private Long storeId;

    /** 资质材料（身份证/健康证/技能证书） */
    private List<QualificationSaveReq> qualifications;
}
