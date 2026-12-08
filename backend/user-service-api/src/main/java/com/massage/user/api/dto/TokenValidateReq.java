package com.massage.user.api.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 会话校验请求：token 换取用户身份（client-service 聚合校验用）
 */
@Data
public class TokenValidateReq implements Serializable {

    /** 会话 token */
    private String token;
}
