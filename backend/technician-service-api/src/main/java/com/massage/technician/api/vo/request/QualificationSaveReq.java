package com.massage.technician.api.vo.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 资质材料提交项（入驻/补交时使用）
 */
@Data
public class QualificationSaveReq implements Serializable {

    /** 材料类型：1身份证 2健康证 3技能证书 */
    private Integer type;

    /** 材料文件 URL */
    private String fileUrl;
}
