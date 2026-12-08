package com.massage.technician.api.vo.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 管理端审核请求：status=1 通过 / 4 驳回（驳回必填 remark）
 */
@Data
public class TechnicianAuditReq implements Serializable {

    /** 审核结论：1 通过（上线接单）/ 4 驳回待修改 */
    private Integer status;

    /** 审核备注/驳回原因 */
    private String remark;
}
