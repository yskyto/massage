package com.massage.admin.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 管理端会话（RBAC 上下文）：登录/token 校验后返回，携带功能角色、权限点与数据权限范围。
 * 管理端认证已内聚于 admin-service（领域隔离），聚合接口据此做权限校验与数据范围透传。
 */
@Data
public class AdminSessionDTO implements Serializable {

    private Long adminUserId;

    private String username;

    private String realName;

    /** 账号类型：0平台运营 1代理商 2客服 */
    private Integer userType;

    /** 代理商ID：user_type=1 时有效 */
    private Long agentId;

    /** 归属城市编码（数据权限"本城市"收窄依据，兼容旧数据） */
    private String cityCode;

    /** 归属组织 ID（数据权限组织维度主依据） */
    private Long orgId;

    /** 归属组织名称 */
    private String orgName;

    /** 绑定门店 ID（门店管理员 store_admin 必填，数据范围按门店过滤） */
    private Long storeId;

    /** 角色编码：super_admin / agent_admin / cs_admin / store_admin */
    private String roleCode;

    /** 角色名称 */
    private String roleName;

    /** 数据范围：0全部数据 1本组织及子组织 2仅本组织 3仅本人 */
    private Integer dataScope;

    /** 角色拥有的权限点编码（前端菜单渲染） */
    private List<String> permCodes;

    /** 当前 JWT 的 jti（仅请求链路内有效，用于注销黑名单；不参与业务序列化） */
    private String jti;
}
