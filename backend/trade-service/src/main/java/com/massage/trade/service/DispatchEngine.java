package com.massage.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.common.result.MassageResult;
import com.massage.ops.api.OpsFeignFacade;
import com.massage.ops.api.dto.CouponReleaseReq;
import com.massage.trade.entity.DispatchLog;
import com.massage.trade.entity.Order;
import com.massage.trade.mapper.DispatchLogMapper;
import com.massage.trade.mapper.OrderMapper;
import com.massage.technician.api.TechnicianFeignFacade;
import com.massage.technician.api.vo.request.TechnicianPageReq;
import com.massage.technician.api.vo.response.TechnicianDTO;
import com.massage.technician.api.vo.response.TechnicianPageResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 派单引擎（智能派单雏形）：
 * 1) 候选选择：已审核 + 在线空闲 + 无进行中订单 + 技能标签匹配服务项目分类；
 *    排序：评分 desc → 拒单数 asc → 订单量 desc，取前 N 作为候选（第 1 名为最终推单技师）。
 * 2) 派单落库 t_dispatch_log；订单不直接绑定技师，等技师 accept（fulfill）确认。
 * 3) 超时兜底：支付后 PUSH_TIMEOUT_MINUTES 内无人接单，自动取消并全额退款。
 * 运营参数（推送超时 N 分钟、候选上限、就近半径）均标注 TODO，上线前由运营校准。
 * <p>LBS 就近增强：Redis Geo（C4 已存技师实时坐标 tech:geo:loc）在用户端定位接入后，
 * 按 GEORADIUS 与用户坐标距离排序优先；当前无用户坐标，先按评分/拒单量排序。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DispatchEngine {

    private final OrderMapper orderMapper;
    private final DispatchLogMapper dispatchLogMapper;
    private final TechnicianFeignFacade technicianFeignFacade;
    private final FundFlowService fundFlowService;
    private final OpsFeignFacade opsFeignFacade;

    /** 技能标签 → 服务分类映射（与 C 端技师列表分类口径一致，含技师数据实际用名） */
    private static final Map<String, Integer> TAG_CATEGORY_MAP;
    static {
        Map<String, Integer> m = new java.util.HashMap<>(Map.of(
                "中式推拿", 1, "泰式SPA", 2, "古法拉伸", 2, "精油SPA", 3,
                "肩颈理疗", 4, "经络疏通", 4, "通络理疗", 4, "理疗", 4, "艾灸", 5));
        m.put("艾灸养生", 5);
        m.put("足疗", 6);
        m.put("非遗采耳", 7);
        m.put("纤体", 8);
        TAG_CATEGORY_MAP = java.util.Collections.unmodifiableMap(m);
    }

    /** 单轮候选上限（推单技师 = 候选第 1 名） */
    private static final int CANDIDATE_LIMIT = 5;
    /** 推送超时（分钟）：支付后 N 分钟内无人接单自动取消，运营参数后置 TODO */
    private static final long PUSH_TIMEOUT_MINUTES = 15L;
    /** 进行中订单状态：已接单 出发 到达 服务中 */
    private static final List<Integer> BUSY_STATUS = List.of(2, 3, 4, 5);

    /**
     * 选择候选技师：已审核 + 在线空闲 + 无进行中订单 + 技能匹配，返回前 N 名技师 ID。
     */
    public List<Long> selectCandidates(Order order) {
        TechnicianPageReq req = new TechnicianPageReq();
        req.setPage(1);
        req.setSize(500);
        req.setStatus(1);      // 已审核
        req.setOnlineStatus(1); // 空闲在线
        req.setCityCode(order.getCityCode());
        MassageResult<TechnicianPageResult> res = technicianFeignFacade.page(req);
        if (res == null || !res.isSuccess() || res.getData() == null
                || res.getData().getRecords() == null) {
            log.warn("派单候选查询失败 orderId={} resp={}", order.getId(), res == null ? null : res.getMessage());
            return Collections.emptyList();
        }
        List<TechnicianDTO> pool = res.getData().getRecords();

        // 1) 技能匹配：技师任一技能标签的分类 == 订单服务项目分类（注意 order.categoryId 为 Long，需 intValue 对齐）
        List<TechnicianDTO> skilled = pool.stream()
                .filter(t -> t.getSkillTags() != null
                        && t.getSkillTags().stream().anyMatch(tag -> {
                    Integer tagCat = TAG_CATEGORY_MAP.get(tag);
                    return tagCat != null && tagCat == order.getCategoryId().intValue();
                }))
                .collect(Collectors.toList());
        if (skilled.isEmpty()) {
            return Collections.emptyList();
        }

        // 2) 排除进行中订单（同一技师不可并行接单）
        List<Long> poolIds = skilled.stream().map(TechnicianDTO::getId).collect(Collectors.toList());
        List<Long> busyIds = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                        .in(Order::getTechnicianId, poolIds)
                        .in(Order::getOrderStatus, BUSY_STATUS)
                        .eq(Order::getIsDeleted, 0))
                .stream().map(Order::getTechnicianId).collect(Collectors.toList());
        List<TechnicianDTO> available = skilled.stream()
                .filter(t -> !busyIds.contains(t.getId()))
                .collect(Collectors.toList());

        // 3) 排序：评分 desc → 订单量 desc（就近增强待用户定位接入）
        return available.stream()
                .sorted(java.util.Comparator
                        .comparing(TechnicianDTO::getAvgScore,
                                java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder()))
                        .thenComparing(t -> t.getOrderCount() == null ? 0 : t.getOrderCount(),
                                java.util.Comparator.reverseOrder()))
                .map(TechnicianDTO::getId)
                .limit(CANDIDATE_LIMIT)
                .collect(Collectors.toList());
    }

    /**
     * 执行派单：写派单流水。幂等：订单已存在未完结派单流水则拒绝。
     * 订单保持待接单(1)，技师接单走 fulfill(accept)（智能派单校验候选名单）。
     */
    public DispatchLog dispatch(Order order) {
        Long existed = dispatchLogMapper.selectCount(new LambdaQueryWrapper<DispatchLog>()
                .eq(DispatchLog::getOrderId, order.getId())
                .eq(DispatchLog::getIsDeleted, 0));
        if (existed != null && existed > 0) {
            throw new IllegalStateException("订单已派单，请勿重复派单");
        }
        List<Long> candidates = selectCandidates(order);
        DispatchLog log2 = new DispatchLog();
        log2.setOrderId(order.getId());
        log2.setDispatchType(2); // 智能派单
        log2.setCandidateTechnicianIds(candidates.isEmpty() ? "" : candidates.toString());
        log2.setFinalTechnicianId(candidates.isEmpty() ? null : candidates.get(0));
        log2.setDispatchResult(candidates.isEmpty() ? 2 : 1); // 1 已推送 2 无候选
        dispatchLogMapper.insert(log2);
        if (candidates.isEmpty()) {
            log.warn("派单无候选技师 orderId={} categoryId={} city={}", order.getId(),
                    order.getCategoryId(), order.getCityCode());
        }
        return log2;
    }

    /**
     * 超时兜底：扫描待接单超时订单（支付后 N 分钟内无人接单）→ 自动取消 + 全额退款，
     * 派单流水标记 dispatch_result=2。由 @Scheduled 每 60s 触发一次。
     * <p><b>仅作用于智能派单单（technicianId 为空）</b>：
     * 用户自选单已绑定技师，停在待接单等技师确认，不参与无人接单自动取消
     * （技师长期不接单由运营介入，V1 后置）。</p>
     */
    @Scheduled(fixedDelay = 60000, initialDelay = 30000)
    public void cancelExpiredDispatch() {
        List<Order> expired = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .eq(Order::getOrderStatus, 1)
                .isNull(Order::getTechnicianId)
                .le(Order::getPayTime, LocalDateTime.now().minusMinutes(PUSH_TIMEOUT_MINUTES))
                .eq(Order::getIsDeleted, 0));
        for (Order o : expired) {
            o.setOrderStatus(9);
            o.setCancelTime(LocalDateTime.now());
            o.setCancelReason("无人接单自动取消");
            o.setCancelFee(new java.math.BigDecimal("0"));
            o.setPayStatus(2);
            o.setRefundStatus(2);
            o.setRefundAmount(o.getPayAmount());
            o.setRefundTime(LocalDateTime.now());
            orderMapper.updateById(o);
            // 担保资金：超时自动取消即全额退款流水（幂等）
            fundFlowService.refundTimeout(o);
            // 优惠券归还（E1：超时取消即释放）
            try {
                CouponReleaseReq rq = new CouponReleaseReq();
                rq.setOrderId(o.getId());
                opsFeignFacade.releaseCoupon(rq);
            } catch (Exception e) {
                log.warn("超时取消归还优惠券失败 orderId={} msg={}", o.getId(), e.getMessage());
            }
            // 派单流水标记超时
            DispatchLog dl = dispatchLogMapper.selectOne(new LambdaQueryWrapper<DispatchLog>()
                    .eq(DispatchLog::getOrderId, o.getId())
                    .eq(DispatchLog::getIsDeleted, 0).last("LIMIT 1"));
            if (dl != null && dl.getDispatchResult() == 1) {
                dl.setDispatchResult(2);
                dispatchLogMapper.updateById(dl);
            }
            log.info("派单超时自动取消 orderId={} orderNo={}", o.getId(), o.getOrderNo());
        }
    }
}
