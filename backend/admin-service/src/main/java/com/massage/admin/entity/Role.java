package com.massage.admin.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 管理端角色（t_role）：功能权限载体 + 数据权限范围（data_scope）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_role")
public class Role extends BaseEntity {

    /** 角色编码：super_admin / agent_admin / cs_admin */
    private String roleCode;

    /** 角色名称 */
    private String roleName;

    /** 数据范围：0全部 1本城市 2仅本人 */
    private Integer dataScope;

    /** 1 启用，0 停用 */
    private Integer status;
}
