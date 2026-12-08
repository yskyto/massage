package com.massage.admin.service.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 角色分页结果
 */
@Data
public class RolePageResult implements Serializable {

    private Long total;

    private List<RoleVO> list;
}
