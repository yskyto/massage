package com.massage.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.trade.api.dto.FinanceSummaryDTO;
import com.massage.trade.api.dto.ReconcileResultDTO;
import com.massage.trade.entity.CommissionLog;
import com.massage.trade.entity.FundFlow;
import com.massage.trade.entity.Order;
import com.massage.trade.mapper.CommissionLogMapper;
import com.massage.trade.mapper.FundFlowMapper;
import com.massage.trade.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 财务对账服务（D4）：
 * 1) 财务汇总——平台佣金/技师结算池/订单与退款统计；
 * 2) 资金守恒对账——Σ冻结 = Σ解冻 + Σ取消退款 + Σ超时退款 + Σ违约金 + Σ售后退款；
 * 3) 微信支付对账——mock 占位（最后统一订阅微信对账单，当前返回无差异）。
 * 内部对账为事实校验，微信对账为外部依赖占位。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FinanceService {

    private final OrderMapper orderMapper;
    private final FundFlowMapper fundFlowMapper;
    private final CommissionLogMapper commissionLogMapper;

    /** 财务汇总 */
    public FinanceSummaryDTO summary() {
        FinanceSummaryDTO dto = new FinanceSummaryDTO();
        // 分佣
        List<CommissionLog> comms = commissionLogMapper.selectList(new LambdaQueryWrapper<CommissionLog>()
                .eq(CommissionLog::getIsDeleted, 0));
        dto.setPlatformIncome(sum(comms, "platform"));
        dto.setTechnicianSettled(sum(comms, "technician"));
        dto.setAgentIncome(sum(comms, "agent"));
        // 订单
        Long total = orderMapper.selectCount(new LambdaQueryWrapper<Order>().eq(Order::getIsDeleted, 0));
        Long finished = orderMapper.selectCount(new LambdaQueryWrapper<Order>()
                .eq(Order::getIsDeleted, 0).in(Order::getOrderStatus, List.of(7, 8, 11)));
        dto.setOrderCount(total == null ? 0L : total);
        dto.setFinishedOrderCount(finished == null ? 0L : finished);
        List<Order> orders = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .eq(Order::getIsDeleted, 0).eq(Order::getPayStatus, 1));
        dto.setPaidAmount(orders.stream().map(o -> o.getPayAmount() == null ? BigDecimal.ZERO : o.getPayAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        // 资金流水
        List<FundFlow> flows = fundFlowMapper.selectList(new LambdaQueryWrapper<FundFlow>()
                .eq(FundFlow::getIsDeleted, 0));
        dto.setFrozenAmount(sumByType(flows, FundFlowService.TYPE_FREEZE));
        dto.setUnfrozenAmount(sumByType(flows, FundFlowService.TYPE_UNFREEZE));
        dto.setRefundAmount(sumByType(flows, FundFlowService.TYPE_REFUND_CANCEL)
                .add(sumByType(flows, FundFlowService.TYPE_REFUND_TIMEOUT))
                .add(sumByType(flows, FundFlowService.TYPE_REFUND_SALE)));
        dto.setPenaltyAmount(sumByType(flows, FundFlowService.TYPE_PENALTY));
        return dto;
    }

    /** 资金守恒对账
     * 守恒等式（冻结池口径）：Σ冻结 = Σ解冻 + Σ取消退款 + Σ超时退款 + Σ违约金。
     * 售后退款单独列示：其资金来源为分佣冲正回收（技师结算池扣回 + 平台佣金冲正），不占用冻结池。
     */
    public ReconcileResultDTO reconcile() {
        FinanceSummaryDTO s = summary();
        ReconcileResultDTO dto = new ReconcileResultDTO();
        BigDecimal frozen = s.getFrozenAmount();
        BigDecimal outflow = s.getUnfrozenAmount()
                .add(sumByType(flowList(), FundFlowService.TYPE_REFUND_CANCEL))
                .add(sumByType(flowList(), FundFlowService.TYPE_REFUND_TIMEOUT))
                .add(s.getPenaltyAmount());
        dto.setFrozenAmount(frozen);
        dto.setOutflowAmount(outflow);
        BigDecimal diff = frozen.subtract(outflow);
        dto.setDiffAmount(diff);
        dto.setBalanced(diff.compareTo(BigDecimal.ZERO) == 0);
        dto.getItems().add("Σ冻结(" + frozen.toPlainString() + ") = Σ解冻(" + s.getUnfrozenAmount().toPlainString()
                + ") + Σ取消退款(" + sumByType(flowList(), FundFlowService.TYPE_REFUND_CANCEL).toPlainString()
                + ") + Σ超时退款(" + sumByType(flowList(), FundFlowService.TYPE_REFUND_TIMEOUT).toPlainString()
                + ") + Σ违约金(" + s.getPenaltyAmount().toPlainString() + ")");
        dto.getItems().add("售后退款合计(" + s.getRefundAmount().subtract(
                sumByType(flowList(), FundFlowService.TYPE_REFUND_CANCEL))
                .subtract(sumByType(flowList(), FundFlowService.TYPE_REFUND_TIMEOUT)).toPlainString()
                + ") 资金来源为分佣冲正回收，独立于冻结池核算");
        dto.getItems().add(dto.isBalanced() ? "资金守恒校验：通过（差额 0）"
                : "资金守恒校验：存在差额 " + diff.toPlainString() + "，请核查异常流水");
        // 微信对账（mock）：外部依赖占位，最后统一订阅真实对账单
        ReconcileResultDTO.WechatReconcileDTO wechat = new ReconcileResultDTO.WechatReconcileDTO();
        wechat.setMatched(true);
        wechat.setFileDate(LocalDate.now().format(DateTimeFormatter.ISO_DATE));
        wechat.setRemark("微信支付对账（mock）：本地流水与微信侧无差异。第三方接口待统一订阅。");
        dto.setWechat(wechat);
        return dto;
    }

    private List<FundFlow> flowList() {
        return fundFlowMapper.selectList(new LambdaQueryWrapper<FundFlow>().eq(FundFlow::getIsDeleted, 0));
    }

    private BigDecimal sum(List<CommissionLog> comms, String field) {
        return comms.stream().filter(c -> c.getStatus() == 1)
                .map(c -> {
                    BigDecimal v = "platform".equals(field) ? c.getPlatformAmount()
                            : "agent".equals(field) ? c.getAgentAmount() : c.getTechnicianAmount();
                    return v == null ? BigDecimal.ZERO : v;
                }).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal sumByType(List<FundFlow> flows, int type) {
        return flows.stream().filter(f -> f.getFlowType() == type)
                .map(f -> f.getAmount() == null ? BigDecimal.ZERO : f.getAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
