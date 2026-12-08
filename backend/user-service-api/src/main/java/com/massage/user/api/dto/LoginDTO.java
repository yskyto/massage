package com.massage.user.api.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * C 端登录/注册返回（token + 用户信息）
 */
@Data
public class LoginDTO implements Serializable {

    private String token;

    private UserDTO user;
}
