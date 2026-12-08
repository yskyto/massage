package com.massage.admin.service.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 管理端账号分页结果
 */
@Data
public class AccountPageResult implements Serializable {

    private Long total;

    private List<AdminAccountVO> list;
}
