package com.massage.client.controller;

import com.massage.client.auth.ClientSessionResolver;
import com.massage.technician.api.TechnicianFeignFacade;
import com.massage.technician.api.vo.response.TechnicianDTO;
import com.massage.trade.api.TradeFeignFacade;
import com.massage.trade.api.dto.AdminOrderPageResult;
import com.massage.trade.api.dto.OrderDTO;
import com.massage.trade.api.dto.RefundApplicationDTO;
import com.massage.trade.api.dto.ReviewDTO;
import com.massage.trade.api.dto.request.CancelReq;
import com.massage.trade.api.dto.request.ExtendReq;
import com.massage.trade.api.dto.request.OrderCreateReq;
import com.massage.trade.api.dto.request.PayAckReq;
import com.massage.trade.api.dto.request.PricePreviewReq;
import com.massage.trade.api.dto.request.RefundApplyReq;
import com.massage.trade.api.dto.request.ReviewSubmitReq;
import com.massage.trade.api.dto.request.UserOrdersReq;
import com.massage.trade.api.dto.response.PricePreviewVO;
import com.massage.trade.api.dto.response.ReviewPageResult;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import lombok.Data;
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

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * C 端交易 BFF：下单 / 支付确认 / 取消 / 我的订单 / 评价 全部经此聚合，
 * 登录态统一从 Authorization 头解析 userId（服务内二次校验归属，防抓包越权）。
 * 功能服务 trade-service 不对网关暴露，仅 BFF 可达。
 */
@RestController
@RequestMapping("/client")
@RequiredArgsConstructor
public class ClientOrderController {

    private final TradeFeignFacade tradeFeignFacade;
    private final TechnicianFeignFacade technicianFeignFacade;
    private final ClientSessionResolver sessionResolver;

    /** 价格试算（下单页确认前展示） */
    @PostMapping("/order/preview")
    public MassageResult<PricePreviewVO> preview(@RequestBody PricePreviewReq req,
                                                 @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        // 带券试算必须登录：userId 取自登录态（防代用他人券）
        if (req.getCouponId() != null) {
            req.setUserId(sessionResolver.requireUserId(auth));
        }
        return tradeFeignFacade.previewPrice(req);
    }

    /** 下单：userId 强制取自登录态，覆盖前端传入值（防越权代下单） */
    @PostMapping("/order/create")
    public MassageResult<OrderDTO> create(@RequestBody OrderCreateReq req,
                                          @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.requireUserId(auth);
        req.setUserId(userId);
        return tradeFeignFacade.createOrder(req);
    }

    /** 支付成功确认：先校验订单归属，再转发 */
    @PostMapping("/order/{id}/pay-ack")
    public MassageResult<OrderDTO> payAck(@PathVariable("id") Long id, @RequestBody PayAckReq req,
                                          @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.requireUserId(auth);
        OrderDTO order = requireOwnOrder(id, userId);
        if (order.getOrderStatus() != 0) {
            throw new BusinessException(MassageResultCode.ORDER_STATUS_ERROR);
        }
        return tradeFeignFacade.payAck(id, req);
    }

    /** 取消订单：userId 取自登录态，转发服务内再校验 */
    @PostMapping("/order/{id}/cancel")
    public MassageResult<OrderDTO> cancel(@PathVariable("id") Long id, @RequestBody CancelReq req,
                                          @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.requireUserId(auth);
        req.setUserId(userId);
        return tradeFeignFacade.cancelOrder(id, req);
    }

    /** 加钟：服务中订单追加时长（C 端用户发起；userId 取自登录态，服务内校验归属） */
    @PostMapping("/order/{id}/extend")
    public MassageResult<OrderDTO> extend(@PathVariable("id") Long id, @RequestBody ExtendReq body,
                                          @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.requireUserId(auth);
        if (body == null || body.getAddMinutes() == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        ExtendReq req = new ExtendReq();
        req.setAddMinutes(body.getAddMinutes());
        req.setUserId(userId);
        return tradeFeignFacade.extendOrder(id, req);
    }

    /** 我的订单（状态 Tab 筛选；聚合技师信息供卡片展示） */
    @GetMapping("/orders")
    public MassageResult<OrderListPageResult> mine(
            @RequestParam(value = "orderStatus", required = false) Integer orderStatus,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.requireUserId(auth);
        UserOrdersReq req = new UserOrdersReq();
        req.setUserId(userId);
        req.setOrderStatus(orderStatus);
        req.setPage(page);
        req.setSize(size);
        MassageResult<AdminOrderPageResult> result = tradeFeignFacade.pageUserOrders(req);
        AdminOrderPageResult pageData = result.getData();
        OrderListPageResult out = new OrderListPageResult();
        out.setTotal(pageData.getTotal());
        List<MineOrderVO> list = new ArrayList<>();
        for (OrderDTO order : pageData.getList()) {
            MineOrderVO vo = new MineOrderVO();
            vo.setOrder(order);
            if (order.getTechnicianId() != null) {
                MassageResult<TechnicianDTO> techResult = technicianFeignFacade.getById(order.getTechnicianId());
                if (techResult.isSuccess()) {
                    vo.setTechnician(techResult.getData());
                }
            }
            list.add(vo);
        }
        out.setList(list);
        return MassageResult.success(out);
    }

    /** 提交评价：userId 取自登录态，服务内校验归属与幂等 */
    @PostMapping("/order/{id}/review")
    public MassageResult<ReviewDTO> review(@PathVariable("id") Long id, @RequestBody ReviewSubmitReq req,
                                           @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.requireUserId(auth);
        req.setUserId(userId);
        return tradeFeignFacade.submitReview(id, req);
    }

    /** 订单评价查询（登录后可见，服务内幂等） */
    @GetMapping("/order/{id}/review")
    public MassageResult<ReviewDTO> orderReview(@PathVariable("id") Long id,
                                                @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.requireUserId(auth);
        requireOwnOrder(id, userId);
        return tradeFeignFacade.getOrderReview(id);
    }

    /** 技师评价分页（详情页公开浏览，无需登录） */
    @GetMapping("/technician/{id}/reviews")
    public MassageResult<ReviewPageResult> technicianReviews(@PathVariable("id") Long id,
                                                             @RequestParam(value = "page", required = false) Integer page,
                                                             @RequestParam(value = "size", required = false) Integer size) {
        return tradeFeignFacade.pageTechnicianReviews(id, page, size);
    }

    /** 订单资金流水（担保冻结/解冻/退款审计；仅本人可见） */
    @GetMapping("/order/{id}/fund-flows")
    public MassageResult<List<com.massage.trade.api.dto.FundFlowDTO>> fundFlows(
            @PathVariable("id") Long id,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.requireUserId(auth);
        requireOwnOrder(id, userId);
        return tradeFeignFacade.fundFlows(id);
    }

    /** 订单归属校验：仅下单用户本人可操作 */
    private OrderDTO requireOwnOrder(Long id, Long userId) {
        MassageResult<OrderDTO> result = tradeFeignFacade.getOrderById(id);
        if (!result.isSuccess() || result.getData() == null) {
            throw new BusinessException(MassageResultCode.ORDER_NOT_FOUND);
        }
        OrderDTO order = result.getData();
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException(MassageResultCode.FORBIDDEN.getCode(), "无权操作该订单");
        }
        return order;
    }

    /** 发起退款申请（仅本人；userId 强制取自登录态） */
    @PostMapping("/order/{id}/refund-apply")
    public MassageResult<RefundApplicationDTO> refundApply(@PathVariable("id") Long id, @RequestBody RefundApplyReq req,
                                                           @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.requireUserId(auth);
        requireOwnOrder(id, userId);
        req.setUserId(userId);
        return tradeFeignFacade.refundApply(id, req);
    }

    /** 订单退款申请查询（仅本人；无则 data=null） */
    @GetMapping("/order/{id}/refund-application")
    public MassageResult<RefundApplicationDTO> refundApplication(@PathVariable("id") Long id,
                                                                 @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        Long userId = sessionResolver.requireUserId(auth);
        requireOwnOrder(id, userId);
        return tradeFeignFacade.getRefundApplication(id);
    }

    /** 我的订单分页结果（订单 + 技师信息） */
    @Data
    public static class OrderListPageResult implements Serializable {
        private long total;
        private List<MineOrderVO> list;
    }

    @Data
    public static class MineOrderVO implements Serializable {
        private OrderDTO order;
        private TechnicianDTO technician;
    }
}
