package com.massage.user.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户信息 DTO（对外暴露，不携带内部敏感字段）
 */
@Data
public class UserDTO implements Serializable {

    private Long id;

    /** 手机号 */
    private String phone;

    /** 昵称 */
    private String nickname;

    /** 头像 URL */
    private String avatar;

    /** 实名状态：0 未实名，1 已实名 */
    private Integer realNameStatus;

    private LocalDateTime createTime;
}
