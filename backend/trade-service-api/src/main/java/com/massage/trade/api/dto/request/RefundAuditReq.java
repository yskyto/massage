package com.massage.trade.api.dto.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 退款审核入参（管理端）：action = approve / reject
 * auditorId / auditorName 由 admin-service 从 RBAC 会话注入，前端不可伪造。
 */
@Data
public class RefundAuditReq implements Serializable {

    /** approve / reject */
    private String action;

    /** 审核备注 */
    private String auditRemark;

    /** 审核人 ID（admin 会话注入） */
    private Long auditorId;

    /** 审核人名称（admin 会话注入） */
    private String auditorName;
}
