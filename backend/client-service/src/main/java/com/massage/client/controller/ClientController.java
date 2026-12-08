package com.massage.client.controller;

import com.massage.client.auth.ClientSessionResolver;
import com.massage.trade.api.dto.OrderDTO;
import com.massage.trade.api.TradeFeignFacade;
import com.massage.technician.api.vo.response.TechnicianDTO;
import com.massage.technician.api.TechnicianFeignFacade;
import com.massage.ops.api.dto.CouponDTO;
import com.massage.ops.api.OpsFeignFacade;
import com.massage.user.api.dto.UserDTO;
import com.massage.user.api.UserFeignFacade;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.Serializable;

/**
 * 客户端聚合接口：订单详情页 = 订单 + 用户 + 技师 + 可用优惠券（一次调用聚合 4 个功能服务）。
 * 登录态：Authorization: Bearer &lt;token&gt;，经 user-service 会话校验（Feign）换取 userId。
 */
@RestController
@RequestMapping("/client")
@RequiredArgsConstructor
public class ClientController {

    private final UserFeignFacade userFeignFacade;
    private final TechnicianFeignFacade technicianFeignFacade;
    private final TradeFeignFacade tradeFeignFacade;
    private final OpsFeignFacade opsFeignFacade;
    private final ClientSessionResolver sessionResolver;

    /** 订单详情页聚合数据 */
    @GetMapping("/order/{id}")
    public MassageResult<OrderDetailVO> getOrderDetail(
            @PathVariable("id") Long id,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.requireUserId(auth);
        MassageResult<OrderDTO> orderResult = tradeFeignFacade.getOrderById(id);
        if (!orderResult.isSuccess() || orderResult.getData() == null) {
            throw new BusinessException(MassageResultCode.ORDER_NOT_FOUND);
        }
        OrderDTO order = orderResult.getData();
        // 归属校验：仅下单用户本人可查看订单详情（防抓包越权读他人订单）
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException(MassageResultCode.FORBIDDEN.getCode(), "无权查看该订单");
        }

        OrderDetailVO vo = new OrderDetailVO();
        vo.setOrder(order);
        vo.setUser(userFeignFacade.getUserById(order.getUserId()).getData());
        vo.setTechnician(technicianFeignFacade.getById(order.getTechnicianId()).getData());
        vo.setCoupon(opsFeignFacade.getCouponById(1L).getData());
        return MassageResult.success(vo);
    }

    @Data
    public static class OrderDetailVO implements Serializable {
        private OrderDTO order;
        private UserDTO user;
        private TechnicianDTO technician;
        private CouponDTO coupon;
    }
}
