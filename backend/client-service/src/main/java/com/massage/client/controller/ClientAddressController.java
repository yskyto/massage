package com.massage.client.controller;

import com.massage.client.auth.ClientSessionResolver;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import com.massage.user.api.UserFeignFacade;
import com.massage.user.api.dto.UserAddressDTO;
import com.massage.user.api.dto.UserAddressSaveReq;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.regex.Pattern;

/**
 * C 端上门地址接口（client-service BFF 门面）：列表 / 新增 / 更新 / 删除。
 * 地址业务在 user-service（Feign 契约），本服务负责 C 端登录态解析与参数校验。
 */
@RestController
@RequestMapping("/client/address")
@RequiredArgsConstructor
public class ClientAddressController {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^1\\d{10}$");

    private final UserFeignFacade userFeignFacade;
    private final ClientSessionResolver sessionResolver;

    /** 当前用户地址列表（默认地址优先） */
    @GetMapping("/list")
    public MassageResult<List<UserAddressDTO>> list(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.requireUserId(auth);
        return userFeignFacade.getUserAddressList(userId);
    }

    /** 新增地址 */
    @PostMapping
    public MassageResult<UserAddressDTO> add(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
            @RequestBody UserAddressSaveReq req) {
        Long userId = sessionResolver.requireUserId(auth);
        validate(req);
        return userFeignFacade.addAddress(userId, req);
    }

    /** 更新地址（传 isDefault=1 切换默认地址） */
    @PutMapping("/{id}")
    public MassageResult<UserAddressDTO> update(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
            @PathVariable("id") Long id,
            @RequestBody UserAddressSaveReq req) {
        Long userId = sessionResolver.requireUserId(auth);
        validate(req);
        return userFeignFacade.updateAddress(userId, id, req);
    }

    /** 删除地址（逻辑删除） */
    @DeleteMapping("/{id}")
    public MassageResult<Void> delete(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
            @PathVariable("id") Long id) {
        Long userId = sessionResolver.requireUserId(auth);
        return userFeignFacade.deleteAddress(userId, id);
    }

    private void validate(UserAddressSaveReq req) {
        if (req == null || !StringUtils.hasText(req.getCityCode())
                || !StringUtils.hasText(req.getAddressDetail())
                || !StringUtils.hasText(req.getContactName())
                || !PHONE_PATTERN.matcher(req.getContactPhone() == null ? "" : req.getContactPhone()).matches()) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "地址信息不完整或联系电话格式不正确");
        }
    }
}
