package com.massage.technician.api.vo.response;

import lombok.Data;

import java.io.Serializable;

/**
 * 资质材料（输入输出复用：新增时 id 为空，type 与 fileUrl 必填）
 */
@Data
public class QualificationDTO implements Serializable {

    /** 资质ID（新增时为 null） */
    private Long id;

    /** 材料类型：1身份证 2健康证 3技能证书 */
    private Integer type;

    /** 材料文件 URL */
    private String fileUrl;

    /** 审核状态：0待审 1通过 2驳回 */
    private Integer status;

    /** 审核备注/驳回原因 */
    private String remark;
}
