package com.massage.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.trade.entity.FundFlow;
import com.massage.trade.entity.Order;
import com.massage.trade.mapper.FundFlowMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * 担保资金流水服务（D1 支付结算基础）
 *
 * 资金守恒：冻结(payAmount) = 解冻(服务完成转技师) + 退款(取消/超时) + 违约金(平台扣留)
 * 所有流水幂等写入：同一订单同一类型仅一条，重复触发不产生脏数据。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FundFlowService {

    public static final int TYPE_FREEZE = 1;   // 支付冻结
    public static final int TYPE_UNFREEZE = 2; // 完成解冻
    public static final int TYPE_REFUND_CANCEL = 3; // 取消退款
    public static final int TYPE_REFUND_TIMEOUT = 4; // 超时退款
    public static final int TYPE_PENALTY = 5;  // 违约金（平台扣留）
    public static final int TYPE_REFUND_SALE = 6; // 售后退款（平台审核通过）

    private final FundFlowMapper fundFlowMapper;

    /**
     * 支付成功：冻结订单实付金额
     */
    public void freeze(Order order, String txNo) {
        if (exists(order.getId(), TYPE_FREEZE)) {
            return;
        }
        FundFlow flow = new FundFlow();
        flow.setOrderId(order.getId());
        flow.setUserId(order.getUserId());
        flow.setTechnicianId(order.getTechnicianId());
        flow.setFlowType(TYPE_FREEZE);
        flow.setAmount(order.getPayAmount());
        flow.setBalance(order.getPayAmount());
        flow.setStatus(1);
        flow.setRemark("支付冻结 交易号=" + (txNo == null ? "" : txNo));
        fundFlowMapper.insert(flow);
        log.info("资金冻结 orderId={} amount={} txNo={}", order.getId(), order.getPayAmount(), txNo);
    }

    /**
     * 服务完成：解冻实付金额，转入技师结算池（D2 分佣引擎拆平台抽佣后实现，D1 全额解冻）
     */
    public void unfreeze(Order order) {
        if (exists(order.getId(), TYPE_UNFREEZE)) {
            return;
        }
        FundFlow flow = new FundFlow();
        flow.setOrderId(order.getId());
        flow.setUserId(order.getUserId());
        flow.setTechnicianId(order.getTechnicianId());
        flow.setFlowType(TYPE_UNFREEZE);
        flow.setAmount(order.getPayAmount());
        flow.setBalance(BigDecimal.ZERO);
        flow.setStatus(1);
        flow.setRemark("服务完成解冻");
        fundFlowMapper.insert(flow);
        log.info("资金解冻 orderId={} amount={} technicianId={}", order.getId(), order.getPayAmount(), order.getTechnicianId());
    }

    /**
     * 用户取消：退款（实付-违约金）+ 违约金扣留流水
     */
    public void refundCancel(Order order) {
        if (exists(order.getId(), TYPE_REFUND_CANCEL)) {
            return;
        }
        FundFlow refund = new FundFlow();
        refund.setOrderId(order.getId());
        refund.setUserId(order.getUserId());
        refund.setTechnicianId(order.getTechnicianId());
        refund.setFlowType(TYPE_REFUND_CANCEL);
        refund.setAmount(order.getRefundAmount() == null ? BigDecimal.ZERO : order.getRefundAmount());
        refund.setBalance(BigDecimal.ZERO);
        refund.setStatus(1);
        refund.setRemark("取消退款 原因=" + (order.getCancelReason() == null ? "" : order.getCancelReason()));
        fundFlowMapper.insert(refund);
        if (order.getCancelFee() != null && order.getCancelFee().compareTo(BigDecimal.ZERO) > 0
                && !exists(order.getId(), TYPE_PENALTY)) {
            FundFlow penalty = new FundFlow();
            penalty.setOrderId(order.getId());
            penalty.setUserId(order.getUserId());
            penalty.setTechnicianId(order.getTechnicianId());
            penalty.setFlowType(TYPE_PENALTY);
            penalty.setAmount(order.getCancelFee());
            penalty.setBalance(BigDecimal.ZERO);
            penalty.setStatus(1);
            penalty.setRemark("违约金扣留（平台）");
            fundFlowMapper.insert(penalty);
        }
        log.info("取消退款 orderId={} refund={} penalty={}", order.getId(), refund.getAmount(), order.getCancelFee());
    }

    /**
     * 派单超时自动取消：全额退款
     */
    public void refundTimeout(Order order) {
        if (exists(order.getId(), TYPE_REFUND_TIMEOUT)) {
            return;
        }
        FundFlow flow = new FundFlow();
        flow.setOrderId(order.getId());
        flow.setUserId(order.getUserId());
        flow.setTechnicianId(order.getTechnicianId());
        flow.setFlowType(TYPE_REFUND_TIMEOUT);
        flow.setAmount(order.getPayAmount());
        flow.setBalance(BigDecimal.ZERO);
        flow.setStatus(1);
        flow.setRemark("派单超时自动取消，全额退款");
        fundFlowMapper.insert(flow);
        log.info("超时退款 orderId={} amount={}", order.getId(), order.getPayAmount());
    }

    /**
     * 售后退款：平台审核通过，按申请金额退款（D3）
     */
    public void refundSale(Order order, BigDecimal amount) {
        if (exists(order.getId(), TYPE_REFUND_SALE)) {
            return;
        }
        FundFlow flow = new FundFlow();
        flow.setOrderId(order.getId());
        flow.setUserId(order.getUserId());
        flow.setTechnicianId(order.getTechnicianId());
        flow.setFlowType(TYPE_REFUND_SALE);
        flow.setAmount(amount == null ? order.getPayAmount() : amount);
        flow.setBalance(BigDecimal.ZERO);
        flow.setStatus(1);
        flow.setRemark("售后退款（平台审核通过）");
        fundFlowMapper.insert(flow);
        log.info("售后退款 orderId={} amount={}", order.getId(), amount);
    }

    /** 订单资金流水（按时间升序） */
    public List<FundFlow> listByOrder(Long orderId) {
        return fundFlowMapper.selectList(new LambdaQueryWrapper<FundFlow>()
                .eq(FundFlow::getOrderId, orderId)
                .eq(FundFlow::getIsDeleted, 0)
                .orderByAsc(FundFlow::getId));
    }

    /** 技师结算池合计（已解冻流水累加，D1 全额口径） */
    public BigDecimal sumUnfrozen(Long technicianId) {
        List<FundFlow> flows = fundFlowMapper.selectList(new LambdaQueryWrapper<FundFlow>()
                .eq(FundFlow::getTechnicianId, technicianId)
                .eq(FundFlow::getFlowType, TYPE_UNFREEZE)
                .eq(FundFlow::getIsDeleted, 0));
        return flows.stream()
                .map(FundFlow::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private boolean exists(Long orderId, int flowType) {
        Long cnt = fundFlowMapper.selectCount(new LambdaQueryWrapper<FundFlow>()
                .eq(FundFlow::getOrderId, orderId)
                .eq(FundFlow::getFlowType, flowType)
                .eq(FundFlow::getIsDeleted, 0));
        return cnt != null && cnt > 0;
    }
}
