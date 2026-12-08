package com.massage.admin.service.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 管理端登录返回（含 RBAC 角色、权限点与数据权限范围）
 */
@Data
@AllArgsConstructor
public class AdminLoginVO implements Serializable {

    /** 管理端会话 token（12 小时有效） */
    private String token;

    /** 账号信息 */
    private AdminUserVO user;

    @Data
    @AllArgsConstructor
    public static class AdminUserVO implements Serializable {
        private Long id;
        private String username;
        private String realName;
        /** 0 平台运营，1 代理商，2 客服 */
        private Integer userType;
        private Long agentId;
        /** 归属城市编码（数据权限"本城市"依据） */
        private String cityCode;
        /** 角色编码：super_admin / agent_admin / cs_admin */
        private String roleCode;
        /** 角色名称 */
        private String roleName;
        /** 数据范围：0全部 1本城市 2仅本人 */
        private Integer dataScope;
        /** 角色拥有的权限点编码（前端菜单渲染） */
        private List<String> permCodes;
    }
}
