package com.massage.client.controller;

import com.massage.client.auth.ClientSessionResolver;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import com.massage.user.api.UserFeignFacade;
import com.massage.user.api.dto.AuthReq;
import com.massage.user.api.dto.LoginDTO;
import com.massage.user.api.dto.UserDTO;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.Serializable;
import java.util.regex.Pattern;

/**
 * C 端账号（client-service BFF 门面，业务维度）：短信验证码 / 注册 / 登录 / 当前用户 / 实名。
 * 业务能力在 user-service（Feign 契约），本服务只做入口编排与参数校验；
 * 鉴权机制（token 校验/会话定位）在 ClientSessionResolver 与 user-service，不在此 Controller。
 */
@RestController
@RequestMapping("/client/account")
@RequiredArgsConstructor
public class ClientAccountController {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^1\\d{10}$");

    private final UserFeignFacade userFeignFacade;
    private final ClientSessionResolver sessionResolver;

    /** 发送短信验证码（开发期 mock 直接返回验证码） */
    @PostMapping("/sms-code")
    public MassageResult<String> sendSmsCode(@RequestBody PhoneReq req) {
        AuthReq authReq = new AuthReq();
        authReq.setPhone(req.getPhone());
        return userFeignFacade.sendSmsCode(authReq);
    }

    /** 注册并自动登录 */
    @PostMapping("/register")
    public MassageResult<LoginDTO> register(@RequestBody CodeReq req) {
        AuthReq authReq = new AuthReq();
        authReq.setPhone(req.getPhone());
        authReq.setSmsCode(req.getSmsCode());
        return userFeignFacade.register(authReq);
    }

    /** 验证码登录 */
    @PostMapping("/login")
    public MassageResult<LoginDTO> login(@RequestBody CodeReq req) {
        AuthReq authReq = new AuthReq();
        authReq.setPhone(req.getPhone());
        authReq.setSmsCode(req.getSmsCode());
        return userFeignFacade.login(authReq);
    }

    /** 当前登录用户 */
    @GetMapping("/me")
    public MassageResult<UserDTO> me(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        String token = sessionResolver.extractToken(auth);
        AuthReq authReq = new AuthReq();
        authReq.setToken(token);
        return userFeignFacade.me(authReq);
    }

    /** 实名认证（开发期 mock 通过） */
    @PostMapping("/real-auth")
    public MassageResult<UserDTO> realAuth(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
            @RequestBody RealAuthReq req) {
        if (req == null || !StringUtils.hasText(req.getRealName()) || !StringUtils.hasText(req.getIdCard())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        String token = sessionResolver.extractToken(auth);
        AuthReq authReq = new AuthReq();
        authReq.setToken(token);
        authReq.setRealName(req.getRealName());
        authReq.setIdCard(req.getIdCard());
        return userFeignFacade.realAuth(authReq);
    }

    @Data
    public static class PhoneReq implements Serializable {
        private String phone;

        public void setPhone(String phone) {
            if (!StringUtils.hasText(phone) || !PHONE_PATTERN.matcher(phone).matches()) {
                throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "手机号格式不正确");
            }
            this.phone = phone;
        }
    }

    @Data
    public static class CodeReq implements Serializable {
        private String phone;
        private String smsCode;

        public void setPhone(String phone) {
            if (!StringUtils.hasText(phone) || !PHONE_PATTERN.matcher(phone).matches()) {
                throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "手机号格式不正确");
            }
            this.phone = phone;
        }

        public void setSmsCode(String smsCode) {
            if (!StringUtils.hasText(smsCode)) {
                throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "验证码不能为空");
            }
            this.smsCode = smsCode;
        }
    }

    @Data
    public static class RealAuthReq implements Serializable {
        private String realName;
        private String idCard;
    }
}
