package com.massage.admin.service.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 权限点视图（权限配置页）
 */
@Data
public class PermissionVO implements Serializable {

    private Long id;

    private String permCode;

    private String permName;

    /** 1 菜单，2 操作/按钮，3 接口 */
    private Integer permType;

    private Long parentId;

    private Integer status;
}
