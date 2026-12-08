package com.massage.admin.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 管理账号-角色关联（t_admin_user_role）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_admin_user_role")
public class AdminUserRole extends BaseEntity {

    /** 管理账号 ID */
    private Long adminUserId;

    /** 角色 ID */
    private Long roleId;
}
