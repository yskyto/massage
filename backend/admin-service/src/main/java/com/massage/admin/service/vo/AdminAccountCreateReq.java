package com.massage.admin.service.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 创建管理端账号请求
 */
@Data
public class AdminAccountCreateReq implements Serializable {

    private String username;

    private String password;

    private String realName;

    /** 0 平台运营，1 代理商，2 客服 */
    private Integer userType;

    private Long agentId;

    /** 归属城市编码（兼容旧数据；标准模型以 orgId 为准） */
    private String cityCode;

    /** 归属组织 ID（数据权限组织维度） */
    private Long orgId;

    /** 绑定门店 ID（角色为门店管理员 store_admin 时必填） */
    private Long storeId;

    /** 绑定角色 ID（必填） */
    private Long roleId;
}
