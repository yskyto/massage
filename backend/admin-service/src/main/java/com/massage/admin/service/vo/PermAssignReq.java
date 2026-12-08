package com.massage.admin.service.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 角色-权限分配请求（全量替换）
 */
@Data
public class PermAssignReq implements Serializable {

    private List<Long> permIds;
}
