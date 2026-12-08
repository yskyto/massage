package com.massage.admin.service.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 创建角色请求
 */
@Data
public class RoleCreateReq implements Serializable {

    private String roleCode;

    private String roleName;

    /** 数据范围：0全部 1本城市 2仅本人 */
    private Integer dataScope;

    /** 初始权限点 ID 列表（可选，创建后单独分配） */
    private Long permIds;
}
