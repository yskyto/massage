package com.massage.admin.service.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 编辑角色请求
 */
@Data
public class RoleUpdateReq implements Serializable {

    private String roleName;

    /** 数据范围：0全部 1本城市 2仅本人 */
    private Integer dataScope;

    /** 1 启用，0 停用 */
    private Integer status;
}
