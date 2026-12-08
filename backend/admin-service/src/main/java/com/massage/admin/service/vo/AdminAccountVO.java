package com.massage.admin.service.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端账号分页项：账号信息 + 绑定角色 + 数据权限范围
 */
@Data
public class AdminAccountVO implements Serializable {

    private Long id;

    private String username;

    private String realName;

    /** 0 平台运营，1 代理商，2 客服 */
    private Integer userType;

    /** 代理商 ID */
    private Long agentId;

    /** 归属城市编码（数据权限"本城市"依据，兼容旧数据） */
    private String cityCode;

    /** 归属组织 ID（数据权限组织维度依据） */
    private Long orgId;

    /** 归属组织名称 */
    private String orgName;

    /** 绑定门店 ID（门店管理员 store_admin 必填） */
    private Long storeId;

    /** 1 正常，0 禁用 */
    private Integer status;

    /** 绑定角色 ID */
    private Long roleId;

    private String roleCode;

    private String roleName;

    /** 角色数据范围：0全部 1本城市 2仅本人 */
    private Integer dataScope;

    private LocalDateTime createTime;

    /** 角色候选（编辑弹窗用；仅在列表场景填充） */
    private List<RoleVO> roleOptions;
}
