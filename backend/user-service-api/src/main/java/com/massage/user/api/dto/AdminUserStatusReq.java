package com.massage.user.api.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 管理端用户状态变更请求（启用/禁用）
 */
@Data
public class AdminUserStatusReq implements Serializable {

    /** 1 正常，0 禁用 */
    private Integer status;
}
