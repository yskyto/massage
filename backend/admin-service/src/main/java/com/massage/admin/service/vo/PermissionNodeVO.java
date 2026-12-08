package com.massage.admin.service.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 权限点 VO（树形：children 递归；菜单/按钮/接口）
 */
@Data
public class PermissionNodeVO implements Serializable {

    private Long id;

    /** 权限编码：如 order:detail */
    private String permCode;

    /** 权限名称 */
    private String permName;

    /** 1 菜单，2 操作/按钮，3 接口 */
    private Integer permType;

    /** 父权限 ID */
    private Long parentId;

    /** 菜单路由（perm_type=1） */
    private String path;

    /** 菜单图标（perm_type=1） */
    private String icon;

    /** 排序 */
    private Integer sort;

    /** 1 启用，0 停用 */
    private Integer status;

    private LocalDateTime createTime;

    /** 子权限 */
    private List<PermissionNodeVO> children;
}
