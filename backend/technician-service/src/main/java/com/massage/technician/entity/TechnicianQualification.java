package com.massage.technician.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 技师资质材料表（t_technician_qualification）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_technician_qualification")
public class TechnicianQualification extends BaseEntity {

    /** 技师 ID */
    private Long technicianId;

    /** 材料类型：1身份证 2健康证 3技能证书 */
    private Integer qualType;

    /** 材料文件 URL */
    private String fileUrl;

    /** 审核状态：0待审 1通过 2驳回 */
    private Integer status;

    /** 审核备注/驳回原因 */
    private String remark;
}
