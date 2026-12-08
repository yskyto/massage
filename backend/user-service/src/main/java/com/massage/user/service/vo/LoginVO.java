package com.massage.user.service.vo;

import com.massage.user.api.dto.UserDTO;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.io.Serializable;

/**
 * 登录 / 注册返回：会话 token + 用户信息
 */
@Data
@AllArgsConstructor
public class LoginVO implements Serializable {

    /** 会话 token（Redis 存储，7 天有效） */
    private String token;

    /** 用户信息 */
    private UserDTO user;
}
