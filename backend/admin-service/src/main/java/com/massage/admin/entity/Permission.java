package com.massage.admin.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 权限点（t_permission）：菜单 / 操作按钮 / 接口
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_permission")
public class Permission extends BaseEntity {

    /** 权限编码：如 order:detail */
    private String permCode;

    /** 权限名称 */
    private String permName;

    /** 1 菜单，2 操作/按钮，3 接口 */
    private Integer permType;

    /** 父权限 ID（菜单层级） */
    private Long parentId;

    /** 菜单路由（perm_type=1 菜单） */
    private String path;

    /** 菜单图标（perm_type=1 菜单） */
    private String icon;

    /** 排序 */
    private Integer sort;

    /** 1 启用，0 停用 */
    private Integer status;
}
