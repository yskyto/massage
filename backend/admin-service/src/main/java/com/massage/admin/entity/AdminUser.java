package com.massage.admin.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 后台 / 代理商账号（massage_admin.t_admin_user，管理端领域）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_admin_user")
public class AdminUser extends BaseEntity {

    /** 登录用户名 */
    private String username;

    /** 密码 hash（BCrypt），不存明文 */
    private String passwordHash;

    /** 真实姓名 */
    private String realName;

    /** 0 平台运营，1 代理商，2 客服 */
    private Integer userType;

    /** 代理商 ID（userType=1 时有值） */
    private Long agentId;

    /** 归属城市编码（数据权限"本城市"依据，兼容旧数据） */
    private String cityCode;

    /** 归属组织 ID（数据权限组织维度依据，标准模型主依据） */
    private Long orgId;

    /** 绑定门店 ID（门店管理员 store_admin 必填，数据权限按门店过滤） */
    private Long storeId;

    /** 1 正常，0 禁用 */
    private Integer status;
}
