package com.massage.user.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 分页结果（管理端用户列表）
 */
@Data
public class UserPageResult implements Serializable {

    /** 总条数 */
    private Long total;

    private List<UserAdminDTO> list;
}
