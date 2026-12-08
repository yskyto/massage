package com.massage.admin.controller;

import com.massage.admin.auth.AdminSessionContext;
import com.massage.admin.auth.RequirePerm;
import com.massage.admin.dto.AdminSessionDTO;
import com.massage.admin.service.AdminOrgService;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import com.massage.trade.api.TradeFeignFacade;
import com.massage.trade.api.dto.AdminOrderPageReq;
import com.massage.trade.api.dto.AdminOrderPageResult;
import com.massage.trade.api.dto.OrderDTO;
import com.massage.user.api.UserFeignFacade;
import com.massage.user.api.dto.UserDTO;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.Serializable;
import java.util.List;

/**
 * 管理端订单聚合（订单域数据在 trade-service，用户域在 user-service，本服务聚合 + RBAC 鉴权 + 数据权限）
 */
@RestController
@RequestMapping("/admin/order")
@RequiredArgsConstructor
public class AdminOrderController {

    private static final String PERM_ORDER_LIST = "order:list";
    private static final String PERM_ORDER_DETAIL = "order:detail";

    private final AdminOrgService adminOrgService;
    private final TradeFeignFacade tradeFeignFacade;
    private final UserFeignFacade userFeignFacade;

    /**
     * 订单分页（order:list；数据权限：按角色 data_scope + 账号组织树解析可见城市集合，
     * 收口到 cityCodes 透传 trade-service 过滤——不同角色看到不同城市的订单）
     */
    @RequirePerm(PERM_ORDER_LIST)
    @GetMapping("/list")
    public MassageResult<AdminOrderPageResult> pageOrders(
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size,
            @RequestParam(value = "orderNo", required = false) String orderNo,
            @RequestParam(value = "orderStatus", required = false) Integer orderStatus) {
        AdminSessionDTO session = AdminSessionContext.get();
        AdminOrderPageReq req = new AdminOrderPageReq();
        req.setPage(page);
        req.setSize(size);
        req.setOrderNo(orderNo);
        req.setOrderStatus(orderStatus);
        // 数据权限：null=全部 / 空=无可见 / 非空=按可见城市集合过滤
        List<String> visibleCities = adminOrgService.findVisibleCityCodes(session.getDataScope(), session.getOrgId());
        req.setCityCodes(visibleCities);
        return tradeFeignFacade.pageAdminOrders(req);
    }

    /** 订单运营明细（聚合订单 + 用户 + RBAC 会话） */
    @RequirePerm(PERM_ORDER_DETAIL)
    @GetMapping("/{id}")
    public MassageResult<OrderAdminVO> getOrderAdminDetail(@PathVariable("id") Long id) {
        AdminSessionDTO session = AdminSessionContext.get();

        MassageResult<OrderDTO> orderResult = tradeFeignFacade.getOrderById(id);
        if (!orderResult.isSuccess() || orderResult.getData() == null) {
            throw new BusinessException(MassageResultCode.ORDER_NOT_FOUND);
        }
        OrderDTO order = orderResult.getData();

        // 数据权限：可见城市集合非 null（非"全部数据"角色）时，订单城市必须命中，否则视为越权
        List<String> visibleCities = adminOrgService.findVisibleCityCodes(session.getDataScope(), session.getOrgId());
        if (visibleCities != null && (order.getCityCode() == null || !visibleCities.contains(order.getCityCode()))) {
            throw new BusinessException(MassageResultCode.FORBIDDEN);
        }

        MassageResult<UserDTO> userResult = userFeignFacade.getUserById(order.getUserId());
        OrderAdminVO vo = new OrderAdminVO();
        vo.setOrder(order);
        vo.setUser(userResult.isSuccess() ? userResult.getData() : null);
        vo.setSession(session);
        return MassageResult.success(vo);
    }

    @Data
    public static class OrderAdminVO implements Serializable {
        private OrderDTO order;
        private UserDTO user;
        /** RBAC 会话：角色 + 数据权限范围（供前端展示） */
        private AdminSessionDTO session;
    }
}
