package com.massage.user.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 管理端用户列表项（运营/代理/客服视角，含脱敏手机号与城市归属）
 */
@Data
public class UserAdminDTO implements Serializable {

    private Long id;

    /** 手机号（管理端展示脱敏） */
    private String phone;

    private String nickname;

    /** 真实姓名（已实名用户） */
    private String realName;

    /** 0 未实名，1 已实名 */
    private Integer isRealAuth;

    /** 城市编码（数据权限"本城市"归属维度） */
    private String cityCode;

    /** 1 正常，0 禁用 */
    private Integer status;

    private LocalDateTime createTime;
}
