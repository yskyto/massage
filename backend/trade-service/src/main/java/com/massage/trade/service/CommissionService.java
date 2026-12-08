package com.massage.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.trade.entity.CommissionLog;
import com.massage.trade.entity.Order;
import com.massage.trade.mapper.CommissionLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 分佣引擎（D2）：服务完成自动分账，订单级流水可审计。
 *
 * 分账规则（当前固定比例）：
 *   技师净得 = 实付 × 技师比例（commissionRatio，如 70.00 = 70%）
 *   平台佣金 = 实付 × (1 - 比例)
 *   代理商分成 = 0（预留：F2 代理商/城市运营端接入后按城市代理商配置填充）
 *
 * 阶梯佣金（PRD：技师月度营收越高平台抽成越低）为运营参数，上线前 TODO 校准；
 * 同一订单分佣幂等：finish_service 重复上报不会产生第二条分佣流水。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CommissionService {

    private final CommissionLogMapper commissionLogMapper;

    /**
     * 服务完成自动分账（幂等）
     */
    public void settle(Order order) {
        if (exists(order.getId())) {
            return;
        }
        BigDecimal pay = order.getPayAmount() == null ? BigDecimal.ZERO : order.getPayAmount();
        BigDecimal ratio = order.getCommissionRatio() == null
                ? BigDecimal.ZERO : order.getCommissionRatio().divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
        BigDecimal technicianAmount = pay.multiply(ratio).setScale(2, RoundingMode.HALF_UP);
        BigDecimal platformAmount = pay.subtract(technicianAmount).setScale(2, RoundingMode.HALF_UP);

        CommissionLog comm = new CommissionLog();
        comm.setOrderId(order.getId());
        comm.setUserId(order.getUserId());
        comm.setTechnicianId(order.getTechnicianId());
        comm.setCommissionRatio(order.getCommissionRatio());
        comm.setTechnicianAmount(technicianAmount);
        comm.setPlatformAmount(platformAmount);
        comm.setAgentAmount(BigDecimal.ZERO);
        comm.setStatus(1);
        comm.setRemark("服务完成自动分账（技师" + ratio.multiply(BigDecimal.valueOf(100)).toPlainString()
                + "% / 平台" + BigDecimal.ONE.subtract(ratio).multiply(BigDecimal.valueOf(100)).toPlainString() + "%）");
        commissionLogMapper.insert(comm);
        log.info("分佣落账 orderId={} pay={} ratio={} tech={} platform={}",
                order.getId(), pay, ratio, technicianAmount, platformAmount);
    }

    /** 技师结算池合计（分佣净得累加，仅有效分佣） */
    public BigDecimal sumTechnician(Long technicianId) {
        List<CommissionLog> logs = commissionLogMapper.selectList(new LambdaQueryWrapper<CommissionLog>()
                .eq(CommissionLog::getTechnicianId, technicianId)
                .eq(CommissionLog::getStatus, 1)
                .eq(CommissionLog::getIsDeleted, 0));
        return logs.stream()
                .map(CommissionLog::getTechnicianAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** 售后退款冲正：该订单分佣标记失效（技师结算池自动扣回，D3） */
    public void revoke(Long orderId) {
        commissionLogMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<CommissionLog>()
                .eq(CommissionLog::getOrderId, orderId)
                .eq(CommissionLog::getStatus, 1)
                .eq(CommissionLog::getIsDeleted, 0)
                .set(CommissionLog::getStatus, 0)
                .set(CommissionLog::getRemark, "售后退款冲正"));
        log.info("分佣冲正 orderId={}", orderId);
    }

    /** 平台收入合计（D4 对账 / F1 BI 复用） */
    public BigDecimal sumPlatform() {
        List<CommissionLog> logs = commissionLogMapper.selectList(new LambdaQueryWrapper<CommissionLog>()
                .eq(CommissionLog::getIsDeleted, 0));
        return logs.stream()
                .map(CommissionLog::getPlatformAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private boolean exists(Long orderId) {
        Long cnt = commissionLogMapper.selectCount(new LambdaQueryWrapper<CommissionLog>()
                .eq(CommissionLog::getOrderId, orderId)
                .eq(CommissionLog::getIsDeleted, 0));
        return cnt != null && cnt > 0;
    }
}
