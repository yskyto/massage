package com.massage.user.api.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * C 端认证请求（纯 DTO，不携带校验注解；校验在聚合服务 Controller 侧）
 */
@Data
public class AuthReq implements Serializable {

    /** 手机号 */
    private String phone;

    /** 短信验证码 */
    private String smsCode;

    /** C 端会话 token（me / real-auth 使用） */
    private String token;

    /** 真实姓名（实名认证） */
    private String realName;

    /** 身份证号（实名认证） */
    private String idCard;
}
