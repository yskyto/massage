package com.massage.client.controller;

import com.massage.client.auth.ClientSessionResolver;
import com.massage.common.result.MassageResult;
import com.massage.ops.api.OpsFeignFacade;
import com.massage.ops.api.dto.CouponClaimReq;
import com.massage.ops.api.dto.CouponTemplateDTO;
import com.massage.ops.api.dto.UserCouponDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * C 端优惠券聚合：领券中心 / 我的券 / 下单选券。
 * 用户身份统一从 Authorization 解析（防抓包代领/越权）。
 */
@RestController
@RequestMapping("/client/coupons")
@RequiredArgsConstructor
public class ClientCouponController {

    private final OpsFeignFacade opsFeignFacade;
    private final ClientSessionResolver sessionResolver;

    /** 领券中心：可领列表 */
    @GetMapping("/claimable")
    public MassageResult<List<CouponTemplateDTO>> claimable() {
        return opsFeignFacade.listClaimableCoupons();
    }

    /** 领取（userId 强制取自登录态） */
    @PostMapping("/{id}/claim")
    public MassageResult<UserCouponDTO> claim(@PathVariable("id") Long id,
                                              @RequestBody(required = false) CouponClaimReq req,
                                              @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.requireUserId(auth);
        CouponClaimReq r = req == null ? new CouponClaimReq() : req;
        r.setUserId(userId);
        return opsFeignFacade.claimCoupon(id, r);
    }

    /** 我的券（status 空查全部；含懒过期） */
    @GetMapping("/mine")
    public MassageResult<List<UserCouponDTO>> mine(@RequestParam(value = "status", required = false) Integer status,
                                                   @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.requireUserId(auth);
        return opsFeignFacade.listUserCoupons(userId, status);
    }

    /** 下单选券：可用券（未用 + 未过期 + 门槛 ≤ 金额） */
    @GetMapping("/usable")
    public MassageResult<List<UserCouponDTO>> usable(@RequestParam("amount") BigDecimal amount,
                                                     @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.requireUserId(auth);
        return opsFeignFacade.listUsableUserCoupons(userId, amount);
    }
}
