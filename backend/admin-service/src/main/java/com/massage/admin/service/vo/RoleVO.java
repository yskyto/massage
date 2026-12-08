package com.massage.admin.service.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 角色视图（含已分配权限点编码）
 */
@Data
public class RoleVO implements Serializable {

    private Long id;

    private String roleCode;

    private String roleName;

    /** 数据范围：0全部 1本城市 2仅本人 */
    private Integer dataScope;

    /** 1 启用，0 停用 */
    private Integer status;

    /** 已分配权限点编码 */
    private List<String> permCodes;

    private LocalDateTime createTime;
}
