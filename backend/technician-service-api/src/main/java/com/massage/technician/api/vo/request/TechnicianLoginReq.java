package com.massage.technician.api.vo.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 技师登录入参：手机号 + 短信验证码。
 * 与 C 端用户体系完全解耦——技师账号独立于 t_user，验证码走技师域 mock（Redis）。
 */
@Data
public class TechnicianLoginReq implements Serializable {

    /** 技师手机号（入驻时登记的 phone，唯一） */
    private String phone;

    /** 短信验证码（技师端 sms-code 接口下发，5 分钟有效） */
    private String smsCode;
}
