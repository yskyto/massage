package com.massage.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import com.massage.ops.api.OpsFeignFacade;
import com.massage.ops.api.dto.CouponReleaseReq;
import com.massage.trade.entity.Order;
import com.massage.trade.entity.RefundApplication;
import com.massage.trade.mapper.OrderMapper;
import com.massage.trade.mapper.RefundApplicationMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 退款申请与审核（D3）：用户对已完成订单（7 待评价 / 8 已完成）发起退款申请，
 * 平台审核：同意 → 售后退款流水 + 分佣冲正 + 订单置 11 已退款；驳回 → 退款单置 2，订单状态不变。
 * 可退状态：7 / 8；同订单仅允许一条进行中的申请（0 待审核）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundService {

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_APPROVED = 1;
    public static final int STATUS_REJECTED = 2;

    private final RefundApplicationMapper refundApplicationMapper;
    private final OrderMapper orderMapper;
    private final FundFlowService fundFlowService;
    private final CommissionService commissionService;
    private final OpsFeignFacade opsFeignFacade;

    /** 用户发起退款申请（状态 7/8；同订单无进行中申请） */
    public RefundApplication apply(Order order, Long userId, String reason, BigDecimal amount) {
        if (order.getOrderStatus() != 7 && order.getOrderStatus() != 8) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "仅服务完成的订单可申请退款");
        }
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException(MassageResultCode.FORBIDDEN.getCode(), "无权操作该订单");
        }
        Long pending = refundApplicationMapper.selectCount(new LambdaQueryWrapper<RefundApplication>()
                .eq(RefundApplication::getOrderId, order.getId())
                .eq(RefundApplication::getStatus, STATUS_PENDING)
                .eq(RefundApplication::getIsDeleted, 0));
        if (pending != null && pending > 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "该订单已有退款申请待审核");
        }
        BigDecimal applyAmount = amount == null || amount.compareTo(BigDecimal.ZERO) <= 0
                ? order.getPayAmount() : amount.min(order.getPayAmount());
        RefundApplication app = new RefundApplication();
        app.setOrderId(order.getId());
        app.setUserId(order.getUserId());
        app.setTechnicianId(order.getTechnicianId());
        app.setAmount(applyAmount);
        app.setReason(reason);
        app.setStatus(STATUS_PENDING);
        refundApplicationMapper.insert(app);
        log.info("退款申请 orderId={} amount={} reason={}", order.getId(), applyAmount, reason);
        return app;
    }

    /**
     * 平台审核：approve → 售后退款流水 + 分佣冲正 + 订单 11 已退款；reject → 退款单驳回
     */
    public RefundApplication audit(Long id, String action, Long auditorId, String auditorName, String auditRemark) {
        RefundApplication app = refundApplicationMapper.selectOne(new LambdaQueryWrapper<RefundApplication>()
                .eq(RefundApplication::getId, id)
                .eq(RefundApplication::getIsDeleted, 0));
        if (app == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "退款单不存在");
        }
        if (app.getStatus() != STATUS_PENDING) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "该退款单已处理，请勿重复审核");
        }
        app.setAuditBy(auditorId);
        app.setAuditName(auditorName);
        app.setAuditRemark(auditRemark);
        app.setAuditTime(LocalDateTime.now());
        if ("approve".equals(action)) {
            Order order = orderMapper.selectById(app.getOrderId());
            if (order == null) {
                throw new BusinessException(MassageResultCode.ORDER_NOT_FOUND);
            }
            fundFlowService.refundSale(order, app.getAmount());
            commissionService.revoke(order.getId());
            // 优惠券归还（E1：售后退款即释放，可再次使用）
            releaseCoupon(order.getId());
            order.setOrderStatus(11);
            order.setRefundStatus(2);
            order.setRefundAmount(app.getAmount());
            order.setRefundTime(LocalDateTime.now());
            orderMapper.updateById(order);
            app.setStatus(STATUS_APPROVED);
            log.info("退款审核通过 refundId={} orderId={} amount={}", app.getId(), app.getOrderId(), app.getAmount());
        } else if ("reject".equals(action)) {
            app.setStatus(STATUS_REJECTED);
            log.info("退款审核驳回 refundId={} orderId={} remark={}", app.getId(), app.getOrderId(), auditRemark);
        } else {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "仅支持 approve / reject");
        }
        refundApplicationMapper.updateById(app);
        return app;
    }

    /** 退款单分页（管理端；status 空 = 全部） */
    public Page<RefundApplication> page(Integer status, Integer page, Integer size) {
        Page<RefundApplication> p = new Page<>(page == null || page < 1 ? 1 : page,
                size == null || size < 1 ? 10 : size);
        return refundApplicationMapper.selectPage(p, new LambdaQueryWrapper<RefundApplication>()
                .eq(status != null, RefundApplication::getStatus, status)
                .eq(RefundApplication::getIsDeleted, 0)
                .orderByDesc(RefundApplication::getId));
    }

    /** 订单的退款申请（用户端；无则 null） */
    public RefundApplication getByOrder(Long orderId) {
        return refundApplicationMapper.selectOne(new LambdaQueryWrapper<RefundApplication>()
                .eq(RefundApplication::getOrderId, orderId)
                .eq(RefundApplication::getIsDeleted, 0).last("LIMIT 1"));
    }

    /** 优惠券归还（E1：售后退款释放，幂等） */
    private void releaseCoupon(Long orderId) {
        try {
            CouponReleaseReq req = new CouponReleaseReq();
            req.setOrderId(orderId);
            opsFeignFacade.releaseCoupon(req);
        } catch (Exception e) {
            log.warn("售后退款归还优惠券失败 orderId={} msg={}", orderId, e.getMessage());
        }
    }
}
