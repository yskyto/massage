package com.massage.trade.facade;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.massage.trade.api.TradeFeignFacade;
import com.massage.trade.api.dto.AdminOrderPageReq;
import com.massage.trade.api.dto.AdminOrderPageResult;
import com.massage.trade.api.dto.CityHeatDTO;
import com.massage.trade.api.dto.DashboardSummaryDTO;
import com.massage.trade.api.dto.FinanceSummaryDTO;
import com.massage.trade.api.dto.FunnelDTO;
import com.massage.trade.api.dto.FundFlowDTO;
import com.massage.trade.api.dto.OrderDTO;
import com.massage.trade.api.dto.ReconcileResultDTO;
import com.massage.trade.api.dto.RefundApplicationDTO;
import com.massage.trade.api.dto.RefundPageResult;
import com.massage.trade.api.dto.ReviewDTO;
import com.massage.trade.api.dto.request.CancelReq;
import com.massage.trade.api.dto.request.ExtendReq;
import com.massage.trade.api.dto.request.FulfillReq;
import com.massage.trade.api.dto.request.LocationReportReq;
import com.massage.trade.api.dto.request.OrderCreateReq;
import com.massage.ops.api.OpsFeignFacade;
import com.massage.ops.api.dto.CouponReleaseReq;
import com.massage.ops.api.dto.CouponUseReq;
import com.massage.ops.api.dto.UserCouponDTO;
import com.massage.trade.api.dto.request.PayAckReq;
import com.massage.trade.api.dto.request.PricePreviewReq;
import com.massage.trade.api.dto.request.RefundApplyReq;
import com.massage.trade.api.dto.request.RefundAuditReq;
import com.massage.trade.api.dto.request.RejectReq;
import com.massage.trade.api.dto.request.ReviewSubmitReq;
import com.massage.trade.api.dto.request.TechnicianOrdersReq;
import com.massage.trade.api.dto.request.UserOrdersReq;
import com.massage.trade.api.dto.response.PricePreviewVO;
import com.massage.trade.api.dto.response.ReviewPageResult;
import com.massage.trade.api.dto.response.TrackPointDTO;
import com.massage.trade.api.dto.TrendPointDTO;
import com.massage.trade.entity.DispatchLog;
import com.massage.trade.entity.FundFlow;
import com.massage.trade.entity.Order;
import com.massage.trade.entity.OrderFulfillLog;
import com.massage.trade.entity.OrderTrack;
import com.massage.trade.entity.RefundApplication;
import com.massage.trade.entity.Review;
import com.massage.trade.mapper.DispatchLogMapper;
import com.massage.trade.mapper.OrderFulfillLogMapper;
import com.massage.trade.mapper.OrderMapper;
import com.massage.trade.mapper.OrderTrackMapper;
import com.massage.trade.mapper.ReviewMapper;
import com.massage.trade.service.CommissionService;
import com.massage.trade.service.DispatchEngine;
import com.massage.trade.service.DashboardService;
import com.massage.trade.service.FinanceService;
import com.massage.trade.service.FundFlowService;
import com.massage.trade.service.RefundService;
import com.massage.technician.api.TechnicianFeignFacade;
import com.massage.technician.api.vo.response.ServiceItemDTO;
import com.massage.technician.api.vo.response.TechnicianDTO;
import com.massage.user.api.UserFeignFacade;
import com.massage.user.api.dto.UserDTO;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 交易服务内部 RPC 门面：implements TradeFeignFacade，路径/签名契约由接口单源定义，
 * Spring MVC 从接口继承映射（类上无需 @RequestMapping，方法上无需重复注解）。
 * 订单域已接入 massage_trade.t_order；cityCodes 为数据权限过滤维度。
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class TradeFacadeImpl implements TradeFeignFacade {

    /** 跨服务调用：user-service（用户）、technician-service（服务项目/技师校验） */
    private final UserFeignFacade userFeignFacade;
    private final TechnicianFeignFacade technicianFeignFacade;
    private final OrderMapper orderMapper;
    private final OrderFulfillLogMapper fulfillLogMapper;
    private final OrderTrackMapper orderTrackMapper;
    private final DispatchLogMapper dispatchLogMapper;
    private final ReviewMapper reviewMapper;
    private final StringRedisTemplate stringRedisTemplate;
    private final DispatchEngine dispatchEngine;
    private final FundFlowService fundFlowService;
    private final CommissionService commissionService;
    private final RefundService refundService;
    private final FinanceService financeService;
    private final DashboardService dashboardService;
    private final OpsFeignFacade opsFeignFacade;

    /** 技师实时坐标 Redis Geo Key（member=技师ID，值为 lng,lat），C5 派单引擎就近检索复用 */
    private static final String TECH_GEO_KEY = "tech:geo:loc";
    /** 可上报坐标的订单状态：已接单(2) 出发(3) 到达(4) 服务中(5) */
    private static final List<Integer> TRACKABLE_STATUS = List.of(2, 3, 4, 5);

    /** 智能派单（技师未定）时的默认技师佣金比例：70.00 = 技师拿 70%（接单后按技师实际值覆盖） */
    private static final BigDecimal DEFAULT_COMMISSION_RATIO = new BigDecimal("70.00");
    /** 预约最早提前量（分钟），运营参数后置 TODO */
    private static final long MIN_BOOK_AHEAD_MINUTES = 30L;

    /** 免费取消窗口（小时）：预约前 N 小时内取消扣违约金，运营参数后置 TODO */
    private static final long FREE_CANCEL_HOURS = 2L;
    /** 违约金比例 P%：0.10 = 扣 10%，运营参数后置 TODO */
    private static final BigDecimal CANCEL_FEE_RATE = new BigDecimal("0.10");

    /**
     * 履约事件 → 状态迁移（from → to）。
     * finish_service 直达 7 待评价（服务完成即进入可评价态，complete_time 同时置位）。
     */
    private static final Map<String, int[]> FULFILL_TRANSITIONS = Map.of(
            "accept", new int[]{1, 2},
            "depart", new int[]{2, 3},
            "arrive", new int[]{3, 4},
            "start_service", new int[]{4, 5},
            "finish_service", new int[]{5, 7}
    );

    @Override
    public MassageResult<OrderDTO> getOrderById(Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Order order = orderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(MassageResultCode.ORDER_NOT_FOUND);
        }
        return MassageResult.success(toDto(order));
    }

    @Override
    public MassageResult<AdminOrderPageResult> pageAdminOrders(AdminOrderPageReq req) {
        int page = req.getPage() == null ? 1 : req.getPage();
        int size = req.getSize() == null ? 10 : req.getSize();
        page = Math.max(1, page);
        size = Math.min(Math.max(1, size), 100);

        // 数据权限：cityCodes null=全部，空集合=无可见城市（返回空页），非空=按集合过滤
        List<String> cities = req.getCityCodes();
        if (cities != null && cities.isEmpty()) {
            AdminOrderPageResult empty = new AdminOrderPageResult();
            empty.setTotal(0L);
            empty.setList(Collections.emptyList());
            return MassageResult.success(empty);
        }

        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(Order::getIsDeleted, 0)
                .orderByDesc(Order::getCreateTime)
                .orderByDesc(Order::getId);
        if (StringUtils.hasText(req.getOrderNo())) {
            wrapper.like(Order::getOrderNo, req.getOrderNo().trim());
        }
        if (req.getOrderStatus() != null) {
            wrapper.eq(Order::getOrderStatus, req.getOrderStatus());
        }
        if (cities != null) {
            wrapper.in(Order::getCityCode, cities);
        }

        Page<Order> result = orderMapper.selectPage(Page.of(page, size), wrapper);
        AdminOrderPageResult out = new AdminOrderPageResult();
        out.setTotal(result.getTotal());
        out.setList(result.getRecords().stream().map(this::toDto).toList());
        return MassageResult.success(out);
    }

    @Override
    public MassageResult<PricePreviewVO> previewPrice(PricePreviewReq req) {
        if (req == null || req.getServiceItemId() == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        ServiceItemDTO item = getOnShelfItem(req.getServiceItemId());
        PricePreviewVO vo = new PricePreviewVO();
        vo.setServiceItemId(item.getId());
        vo.setServiceName(item.getName());
        vo.setDurationMin(item.getDurationMin());
        vo.setTotalAmount(item.getPrice());
        // 优惠券试算（E1）：带券则校验可用并按券计算优惠
        BigDecimal couponAmount = BigDecimal.ZERO;
        if (req.getCouponId() != null) {
            couponAmount = calcCouponDiscount(req.getUserId(), req.getCouponId(), item.getPrice());
        }
        vo.setCouponAmount(couponAmount);
        vo.setPayAmount(item.getPrice().subtract(couponAmount));
        return MassageResult.success(vo);
    }

    @Override
    public MassageResult<OrderDTO> createOrder(OrderCreateReq req) {
        if (req == null || req.getUserId() == null || req.getServiceItemId() == null
                || req.getBookDate() == null || req.getBookStart() == null
                || !StringUtils.hasText(req.getCityCode())
                || !StringUtils.hasText(req.getAddressSnapshot())
                || !StringUtils.hasText(req.getContactName())
                || !StringUtils.hasText(req.getContactPhone())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }

        // 预约时间校验：不早于当前时间 + 提前量（运营参数后置）
        LocalDateTime bookDateTime = LocalDateTime.of(req.getBookDate(), req.getBookStart());
        if (bookDateTime.isBefore(LocalDateTime.now().plusMinutes(MIN_BOOK_AHEAD_MINUTES))) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "预约时间需至少提前30分钟");
        }

        // 服务项目：存在且上架，快照价格/时长/名称/分类
        ServiceItemDTO item = getOnShelfItem(req.getServiceItemId());

        // 预约结束时间：缺省按服务时长推算
        LocalTime bookEnd = req.getBookEnd();
        if (bookEnd == null) {
            bookEnd = req.getBookStart().plusMinutes(item.getDurationMin());
        }
        if (!bookEnd.isAfter(req.getBookStart())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "预约结束时间需晚于开始时间");
        }

        // 自选技师校验；智能派单佣金默认值
        Long technicianId = req.getTechnicianId();
        Long storeId = null;
        BigDecimal commissionRatio = DEFAULT_COMMISSION_RATIO;
        if (technicianId != null) {
            TechnicianDTO tech = getAuditedTechnician(technicianId);
            commissionRatio = tech.getCommissionRatio() == null ? DEFAULT_COMMISSION_RATIO : tech.getCommissionRatio();
            storeId = tech.getStoreId();
        }

        // 幂等防重：同用户+项目+日期+时段，且订单未完结（待支付/待接单）视为重复下单
        Long duplicate = orderMapper.selectCount(new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, req.getUserId())
                .eq(Order::getServiceItemId, req.getServiceItemId())
                .eq(Order::getBookDate, req.getBookDate())
                .eq(Order::getBookStart, req.getBookStart())
                .eq(Order::getIsDeleted, 0)
                .in(Order::getOrderStatus, 0, 1));
        if (duplicate != null && duplicate > 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "相同预约时段已存在进行中的订单");
        }

        Order order = new Order();
        order.setOrderNo(String.valueOf(IdWorker.getId()));
        order.setUserId(req.getUserId());
        order.setTechnicianId(technicianId);
        order.setStoreId(storeId);
        order.setServiceItemId(item.getId());
        order.setServiceName(item.getName());
        order.setCategoryId(item.getCategoryId());
        order.setDurationMin(item.getDurationMin());
        order.setCityCode(req.getCityCode());
        // 订单类型：1 用户自选技师 / 2 智能派单（C5 派单引擎在支付后自动触发）
        order.setOrderType(technicianId == null ? 2 : 1);
        order.setBookDate(req.getBookDate());
        order.setBookStart(req.getBookStart());
        order.setBookEnd(bookEnd);
        order.setAddressSnapshot(req.getAddressSnapshot());
        order.setContactName(req.getContactName());
        order.setContactPhone(req.getContactPhone());
        order.setTotalAmount(item.getPrice());
        // 优惠券（E1）：下单时校验可用券并占用；优惠后实付
        BigDecimal couponAmount = BigDecimal.ZERO;
        Long couponId = req.getCouponId();
        if (couponId != null) {
            couponAmount = calcCouponDiscount(req.getUserId(), couponId, item.getPrice());
        }
        order.setCouponAmount(couponAmount);
        order.setPayAmount(item.getPrice().subtract(couponAmount));
        order.setCommissionRatio(commissionRatio);
        order.setOrderStatus(0);
        order.setPayStatus(0);
        order.setCancelFee(BigDecimal.ZERO);
        order.setRefundStatus(0);
        order.setRefundAmount(BigDecimal.ZERO);
        order.setEvaluateStatus(0);
        order.setRemark(req.getRemark());
        orderMapper.insert(order);
        // 下单成功即占用优惠券（幂等；占用失败回滚下单）
        if (couponId != null) {
            CouponUseReq useReq = new CouponUseReq();
            useReq.setCouponId(couponId);
            useReq.setUserId(req.getUserId());
            useReq.setOrderId(order.getId());
            opsFeignFacade.useCoupon(useReq);
        }
        return MassageResult.success(toDto(order));
    }

    @Override
    public MassageResult<OrderDTO> extendOrder(Long id, ExtendReq req) {
        if (req == null || req.getAddMinutes() == null || req.getAddMinutes() < 15 || req.getAddMinutes() > 180) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "加钟时长需在 15~180 分钟之间");
        }
        Order parent = getOrder(id);
        // 仅服务中可加钟
        if (parent.getOrderStatus() != 5) {
            throw new BusinessException(MassageResultCode.ORDER_STATUS_ERROR.getCode(), "仅服务中的订单可加钟");
        }
        // 归属校验：技师/用户发起须与父单匹配（至少一个维度由 BFF 注入）
        if (req.getTechnicianId() != null && !req.getTechnicianId().equals(parent.getTechnicianId())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "技师与订单不匹配");
        }
        if (req.getUserId() != null && !req.getUserId().equals(parent.getUserId())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "无权操作该订单");
        }

        // 单价 = 父单总价 / 父单时长（分钟），加钟价 = 单价 × 追加分钟
        int parentMinutes = parent.getDurationMin() == null || parent.getDurationMin() <= 0 ? 60 : parent.getDurationMin();
        BigDecimal pricePerMin = parent.getTotalAmount().divide(BigDecimal.valueOf(parentMinutes), 2, RoundingMode.HALF_UP);
        BigDecimal extendAmount = pricePerMin.multiply(BigDecimal.valueOf(req.getAddMinutes())).setScale(2, RoundingMode.HALF_UP);

        Order child = new Order();
        child.setOrderNo(String.valueOf(IdWorker.getId()));
        child.setUserId(parent.getUserId());
        child.setTechnicianId(parent.getTechnicianId());
        child.setStoreId(parent.getStoreId());
        child.setServiceItemId(parent.getServiceItemId());
        child.setServiceName(parent.getServiceName());
        child.setCategoryId(parent.getCategoryId());
        child.setDurationMin(req.getAddMinutes());
        child.setCityCode(parent.getCityCode());
        child.setOrderType(3); // 加钟子订单
        child.setParentOrderId(parent.getId());
        child.setBookDate(parent.getBookDate());
        child.setBookStart(parent.getBookStart());
        child.setBookEnd(parent.getBookEnd());
        child.setAddressSnapshot(parent.getAddressSnapshot());
        child.setContactName(parent.getContactName());
        child.setContactPhone(parent.getContactPhone());
        child.setTotalAmount(extendAmount);
        child.setCouponAmount(BigDecimal.ZERO);
        child.setPayAmount(extendAmount);
        child.setCommissionRatio(parent.getCommissionRatio());
        child.setOrderStatus(0);
        child.setPayStatus(0);
        child.setCancelFee(BigDecimal.ZERO);
        child.setRefundStatus(0);
        child.setRefundAmount(BigDecimal.ZERO);
        child.setEvaluateStatus(0);
        child.setRemark("加钟：" + req.getAddMinutes() + " 分钟");
        orderMapper.insert(child);
        log.info("加钟子订单已创建 parentOrderId={} childOrderId={} minutes={} amount={}",
                parent.getId(), child.getId(), req.getAddMinutes(), extendAmount);
        return MassageResult.success(toDto(child));
    }

    @Override
    public MassageResult<OrderDTO> payAck(Long id, PayAckReq req) {
        Order order = getOrder(id);
        if (order.getOrderStatus() != 0) {
            throw new BusinessException(MassageResultCode.ORDER_STATUS_ERROR);
        }
        order.setOrderStatus(1);
        order.setPayStatus(1);
        order.setPayTime(LocalDateTime.now());
        if (req != null && StringUtils.hasText(req.getTransactionNo())) {
            order.setTransactionNo(req.getTransactionNo());
        }
        orderMapper.updateById(order);
        // 担保资金：支付成功即冻结实付金额（幂等；D2 分佣引擎接入后按净得拆分解冻）
        fundFlowService.freeze(order, order.getTransactionNo());
        // 加钟子单支付后：父单服务时长顺延（展示口径），子单进入已接单(2)跟随父单履约
        if (order.getOrderType() != null && order.getOrderType() == 3 && order.getParentOrderId() != null) {
            Order parent = orderMapper.selectById(order.getParentOrderId());
            if (parent != null) {
                int addMin = order.getDurationMin() == null ? 0 : order.getDurationMin();
                parent.setDurationMin((parent.getDurationMin() == null ? 0 : parent.getDurationMin()) + addMin);
                if (parent.getBookEnd() != null) {
                    parent.setBookEnd(parent.getBookEnd().plusMinutes(addMin));
                }
                orderMapper.updateById(parent);
                log.info("加钟子单支付完成，父单时长顺延 parentOrderId={} addMinutes={}",
                        parent.getId(), addMin);
            }
            order.setOrderStatus(2); // 加钟无需技师再接单，直接视为已确认
            orderMapper.updateById(order);
        }
        // 智能派单单：支付成功即触发派单（候选技师落 t_dispatch_log，等待技师 accept）
        if (order.getTechnicianId() == null) {
            try {
                dispatchEngine.dispatch(order);
            } catch (Exception e) {
                // 派单失败不影响支付确认；订单保持待接单，超时兜底任务会自动取消
                log.warn("支付后自动派单失败 orderId={} msg={}", order.getId(), e.getMessage());
            }
        }
        return MassageResult.success(toDto(order));
    }

    @Override
    public MassageResult<OrderDTO> dispatch(Long id) {
        Order order = getOrder(id);
        if (order.getOrderStatus() != 1) {
            throw new BusinessException(MassageResultCode.ORDER_STATUS_ERROR.getCode(), "仅待接单订单可派单");
        }
        if (order.getTechnicianId() != null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "自选技师订单无需派单");
        }
        try {
            dispatchEngine.dispatch(order);
        } catch (IllegalStateException e) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), e.getMessage());
        }
        return MassageResult.success(toDto(order));
    }

    @Override
    public MassageResult<OrderDTO> fulfill(Long id, FulfillReq req) {
        if (req == null || !StringUtils.hasText(req.getEventType())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        int[] transition = FULFILL_TRANSITIONS.get(req.getEventType());
        if (transition == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "未知履约事件：" + req.getEventType());
        }
        Order order = getOrder(id);
        if (order.getOrderStatus() != transition[0]) {
            throw new BusinessException(MassageResultCode.ORDER_STATUS_ERROR);
        }

        // accept：智能派单单技师为 null，接单时绑定并校验已审核 + 必须在派单候选名单；其余事件要求技师与订单匹配
        Long techId = req.getTechnicianId();
        if ("accept".equals(req.getEventType())) {
            if (order.getTechnicianId() == null) {
                if (techId == null) {
                    throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "接单必须携带技师ID");
                }
                // 智能派单：技师须在候选名单（防越权抢单）
                DispatchLog dl = dispatchLogMapper.selectOne(new LambdaQueryWrapper<DispatchLog>()
                        .eq(DispatchLog::getOrderId, order.getId())
                        .eq(DispatchLog::getIsDeleted, 0).last("LIMIT 1"));
                if (dl == null || dl.getCandidateTechnicianIds() == null
                        || !dl.getCandidateTechnicianIds().contains(String.valueOf(techId))) {
                    throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "技师不在派单候选名单");
                }
                TechnicianDTO tech = getAuditedTechnician(techId);
                order.setTechnicianId(techId);
                order.setStoreId(tech.getStoreId());
                order.setCommissionRatio(tech.getCommissionRatio() == null ? DEFAULT_COMMISSION_RATIO : tech.getCommissionRatio());
            } else if (!order.getTechnicianId().equals(techId)) {
                throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "技师与订单不匹配");
            }
        } else if (techId == null || !order.getTechnicianId().equals(techId)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "技师与订单不匹配");
        }

        // 状态迁移
        order.setOrderStatus(transition[1]);
        if ("finish_service".equals(req.getEventType())) {
            order.setCompleteTime(LocalDateTime.now());
            order.setFinishTime(LocalDateTime.now());
        }
        orderMapper.updateById(order);

        // 担保资金：服务完成即解冻实付金额转入技师结算池（幂等；D2 起由分佣引擎拆平台抽佣）
        if ("finish_service".equals(req.getEventType())) {
            fundFlowService.unfreeze(order);
            // 分佣引擎：平台佣金 + 技师净得自动分账（幂等；代理商分成 F2 接入）
            commissionService.settle(order);
            // 加钟联动：父单服务完成，已支付的加钟子单（已接单 2）一并完成并结算（无评价环节）
            completeExtendChildren(order.getId());
        }

        // 履约流水
        OrderFulfillLog log = new OrderFulfillLog();
        log.setOrderId(order.getId());
        log.setEventType(req.getEventType());
        log.setEventDesc(req.getEventDesc());
        log.setEventTime(LocalDateTime.now());
        log.setTechnicianId(order.getTechnicianId());
        fulfillLogMapper.insert(log);
        return MassageResult.success(toDto(order));
    }

    @Override
    public MassageResult<OrderDTO> cancelOrder(Long id, CancelReq req) {
        Order order = getOrder(id);
        // 归属校验：聚合层透传 userId，服务内校验
        if (req == null || req.getUserId() == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        if (!order.getUserId().equals(req.getUserId())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "无权操作该订单");
        }
        int status = order.getOrderStatus();
        // 可取消：0 待支付、1 待接单、2 已接单、3 技师出发、4 技师到达；服务中(5)及之后不可取消
        if (status < 0 || status > 4) {
            throw new BusinessException(MassageResultCode.ORDER_STATUS_ERROR);
        }

        BigDecimal cancelFee = BigDecimal.ZERO;
        if (status >= 1) {
            // 已支付订单按窗口规则：预约前 N 小时内取消扣违约金 P%；技师出发(3)后一律按 P%
            LocalDateTime bookDateTime = LocalDateTime.of(order.getBookDate(), order.getBookStart());
            boolean withinWindow = Duration.between(LocalDateTime.now(), bookDateTime).toHours() < FREE_CANCEL_HOURS;
            if (status >= 3 || withinWindow) {
                cancelFee = order.getPayAmount().multiply(CANCEL_FEE_RATE).setScale(2, RoundingMode.HALF_UP);
            }
        }

        order.setOrderStatus(9);
        order.setCancelTime(LocalDateTime.now());
        order.setCancelReason(req.getReason());
        order.setCancelFee(cancelFee);
        if (status >= 1) {
            // 已支付：取消即退款（资金流水与真实退款在 D 阶段接入）
            order.setPayStatus(2);
            order.setRefundStatus(2);
            order.setRefundAmount(order.getPayAmount().subtract(cancelFee));
            order.setRefundTime(LocalDateTime.now());
        }
        orderMapper.updateById(order);
        // 担保资金：取消即退款（退款 + 违约金扣留流水，幂等）
        if (status >= 1) {
            fundFlowService.refundCancel(order);
        }
        // 优惠券归还（E1：取消即释放，可再次使用）
        releaseOrderCoupon(order.getId());
        return MassageResult.success(toDto(order));
    }

    @Override
    public MassageResult<Void> reportLocation(Long id, LocationReportReq req) {
        if (req == null || req.getTechnicianId() == null || req.getLat() == null || req.getLng() == null
                || req.getLat() < -90 || req.getLat() > 90 || req.getLng() < -180 || req.getLng() > 180) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Order order = getOrder(id);
        if (!TRACKABLE_STATUS.contains(order.getOrderStatus())) {
            throw new BusinessException(MassageResultCode.ORDER_STATUS_ERROR.getCode(), "当前订单状态不可上报位置");
        }
        if (order.getTechnicianId() == null || !order.getTechnicianId().equals(req.getTechnicianId())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "技师与订单不匹配");
        }

        // 1) Redis Geo 存实时坐标（注意 Geo 坐标序为 lng,lat）
        stringRedisTemplate.opsForGeo().add(TECH_GEO_KEY,
                new Point(req.getLng(), req.getLat()),
                String.valueOf(order.getTechnicianId()));

        // 2) 轨迹落库
        OrderTrack track = new OrderTrack();
        track.setOrderId(order.getId());
        track.setTechnicianId(order.getTechnicianId());
        track.setLat(BigDecimal.valueOf(req.getLat()));
        track.setLng(BigDecimal.valueOf(req.getLng()));
        track.setReportTime(LocalDateTime.now());
        orderTrackMapper.insert(track);
        return MassageResult.success(null);
    }

    @Override
    public MassageResult<List<TrackPointDTO>> queryTrack(Long id) {
        getOrder(id);
        List<OrderTrack> tracks = orderTrackMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<OrderTrack>()
                        .eq(OrderTrack::getOrderId, id)
                        .orderByAsc(OrderTrack::getReportTime));
        if (tracks.isEmpty()) {
            return MassageResult.success(Collections.emptyList());
        }
        List<TrackPointDTO> points = tracks.stream().map(t -> {
            TrackPointDTO dto = new TrackPointDTO();
            dto.setLat(t.getLat().doubleValue());
            dto.setLng(t.getLng().doubleValue());
            dto.setReportTime(t.getReportTime());
            return dto;
        }).collect(Collectors.toList());
        return MassageResult.success(points);
    }

    @Override
    public MassageResult<ReviewDTO> submitReview(Long id, ReviewSubmitReq req) {
        if (req == null || req.getUserId() == null || req.getScore() == null
                || req.getScore() < 1 || req.getScore() > 5) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Order order = getOrder(id);
        // 幂等优先：同订单已评价直接拒绝（无论当前状态，避免重复评价落入状态报错）
        Long existed = reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .eq(Review::getOrderId, id).eq(Review::getIsDeleted, 0));
        if (existed != null && existed > 0) {
            throw new BusinessException(MassageResultCode.REVIEW_ALREADY_EXISTS);
        }
        // 仅服务完成进入待评价(7)可评价
        if (order.getOrderStatus() != 7) {
            throw new BusinessException(MassageResultCode.ORDER_STATUS_ERROR);
        }
        // 评价归属：下单用户本人
        if (!order.getUserId().equals(req.getUserId())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "无权评价该订单");
        }
        if (req.getContent() != null && req.getContent().length() > 500) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "评价内容最多500字");
        }

        Review review = new Review();
        review.setOrderId(order.getId());
        review.setTechnicianId(order.getTechnicianId());
        review.setUserId(order.getUserId());
        review.setScore(req.getScore());
        review.setContent(req.getContent());
        review.setImgUrls(joinImgUrls(req.getImgUrls()));
        review.setIsAnonymous(req.getIsAnonymous() != null && req.getIsAnonymous() == 1 ? 1 : 0);
        reviewMapper.insert(review);

        // 订单闭环：7 待评价 → 8 已完成
        order.setOrderStatus(8);
        order.setEvaluateStatus(1);
        order.setFinishTime(LocalDateTime.now());
        orderMapper.updateById(order);
        return MassageResult.success(toReviewDto(review));
    }

    @Override
    public MassageResult<ReviewDTO> getOrderReview(Long id) {
        getOrder(id);
        Review review = reviewMapper.selectOne(new LambdaQueryWrapper<Review>()
                .eq(Review::getOrderId, id).eq(Review::getIsDeleted, 0).last("LIMIT 1"));
        return MassageResult.success(review == null ? null : toReviewDto(review));
    }

    @Override
    public MassageResult<ReviewPageResult> pageTechnicianReviews(Long technicianId, Integer page, Integer size) {
        if (technicianId == null || technicianId <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        int p = page == null ? 1 : Math.max(1, page);
        int s = size == null ? 10 : Math.min(Math.max(1, size), 50);
        Page<Review> result = reviewMapper.selectPage(Page.of(p, s),
                new LambdaQueryWrapper<Review>()
                        .eq(Review::getTechnicianId, technicianId)
                        .eq(Review::getIsDeleted, 0)
                        .orderByDesc(Review::getCreateTime));
        ReviewPageResult out = new ReviewPageResult();
        out.setTotal(result.getTotal());
        out.setList(result.getRecords().stream().map(this::toReviewDto).toList());
        return MassageResult.success(out);
    }

    @Override
    public MassageResult<AdminOrderPageResult> pageUserOrders(UserOrdersReq req) {
        if (req == null || req.getUserId() == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        int page = req.getPage() == null ? 1 : Math.max(1, req.getPage());
        int size = req.getSize() == null ? 10 : Math.min(Math.max(1, req.getSize()), 50);
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, req.getUserId())
                .eq(Order::getIsDeleted, 0)
                .orderByDesc(Order::getCreateTime)
                .orderByDesc(Order::getId);
        if (req.getOrderStatus() != null) {
            wrapper.eq(Order::getOrderStatus, req.getOrderStatus());
        }
        Page<Order> result = orderMapper.selectPage(Page.of(page, size), wrapper);
        AdminOrderPageResult out = new AdminOrderPageResult();
        out.setTotal(result.getTotal());
        out.setList(result.getRecords().stream().map(this::toDto).toList());
        return MassageResult.success(out);
    }

    @Override
    public MassageResult<AdminOrderPageResult> pageTechnicianOrders(TechnicianOrdersReq req) {
        if (req == null || req.getTechnicianId() == null || !StringUtils.hasText(req.getStatusGroup())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Long techId = req.getTechnicianId();
        int page = req.getPage() == null ? 1 : Math.max(1, req.getPage());
        int size = req.getSize() == null ? 10 : Math.min(Math.max(1, req.getSize()), 50);

        List<Order> all;
        switch (req.getStatusGroup()) {
            case "pending" -> {
                // 待接单：status=1 且（自选我 或 派单候选含我且未拒单）
                List<Order> pending = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                        .eq(Order::getOrderStatus, 1).eq(Order::getIsDeleted, 0)
                        .orderByDesc(Order::getCreateTime).orderByDesc(Order::getId));
                all = pending.stream().filter(o -> isPendingForTech(o, techId)).toList();
            }
            case "processing" -> all = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                    .eq(Order::getTechnicianId, techId).eq(Order::getIsDeleted, 0)
                    .in(Order::getOrderStatus, List.of(2, 3, 4, 5))
                    .orderByDesc(Order::getCreateTime).orderByDesc(Order::getId));
            case "history" -> all = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                    .eq(Order::getTechnicianId, techId).eq(Order::getIsDeleted, 0)
                    .in(Order::getOrderStatus, List.of(7, 8, 11))
                    .orderByDesc(Order::getCreateTime).orderByDesc(Order::getId));
            default -> throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "未知状态分组");
        }
        int from = Math.min((page - 1) * size, all.size());
        int to = Math.min(from + size, all.size());
        AdminOrderPageResult out = new AdminOrderPageResult();
        out.setTotal((long) all.size());
        out.setList(all.subList(from, to).stream().map(this::toDto).toList());
        return MassageResult.success(out);
    }

    /** 是否进入某技师待接单列表：未被本人拒绝，且（自选本人 或 派单候选含本人） */
    private boolean isPendingForTech(Order order, Long techId) {
        List<DispatchLog> logs = dispatchLogMapper.selectList(new LambdaQueryWrapper<DispatchLog>()
                .eq(DispatchLog::getOrderId, order.getId()).eq(DispatchLog::getIsDeleted, 0));
        // 优先判拒绝记录：无论自选/派单，本人拒过即不再展示
        for (DispatchLog dl : logs) {
            if (dl.getFinalTechnicianId() != null && dl.getFinalTechnicianId().equals(techId)
                    && dl.getDispatchResult() != null && dl.getDispatchResult() == 3) {
                return false;
            }
        }
        if (techId.equals(order.getTechnicianId())) {
            return true;
        }
        for (DispatchLog dl : logs) {
            if (dl.getDispatchResult() != null && dl.getDispatchResult() == 1
                    && parseCandidates(dl.getCandidateTechnicianIds()).contains(techId)) {
                return true;
            }
        }
        return false;
    }

    /** 派单候选字符串 "[457, 404, 1]" → [457, 404, 1] */
    private List<Long> parseCandidates(String raw) {
        if (!StringUtils.hasText(raw)) {
            return Collections.emptyList();
        }
        return Arrays.stream(raw.replace("[", "").replace("]", "").split(","))
                .map(String::trim).filter(StringUtils::hasText).map(Long::parseLong).toList();
    }

    @Override
    public MassageResult<OrderDTO> rejectOrder(Long id, RejectReq req) {
        if (req == null || req.getTechnicianId() == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Order order = getOrder(id);
        if (order.getOrderStatus() != 1) {
            throw new BusinessException(MassageResultCode.ORDER_STATUS_ERROR.getCode(), "仅待接单订单可拒单");
        }
        Long techId = req.getTechnicianId();
        boolean eligible;
        if (order.getTechnicianId() != null) {
            eligible = order.getTechnicianId().equals(techId); // 自选单仅本人
        } else {
            eligible = isCandidateForOrder(order, techId);      // 智能单仅候选技师
        }
        if (!eligible) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "非本单技师，无权拒单");
        }
        // 已拒过不可重复拒（防重复审计记录）
        Long rejected = dispatchLogMapper.selectCount(new LambdaQueryWrapper<DispatchLog>()
                .eq(DispatchLog::getOrderId, order.getId())
                .eq(DispatchLog::getFinalTechnicianId, techId)
                .eq(DispatchLog::getDispatchResult, 3)
                .eq(DispatchLog::getIsDeleted, 0));
        if (rejected != null && rejected > 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "已拒单，请勿重复操作");
        }
        DispatchLog log = new DispatchLog();
        log.setOrderId(order.getId());
        log.setDispatchType(0);
        DispatchLog latest = dispatchLogMapper.selectOne(new LambdaQueryWrapper<DispatchLog>()
                .eq(DispatchLog::getOrderId, order.getId()).eq(DispatchLog::getIsDeleted, 0).last("LIMIT 1"));
        if (latest != null) {
            log.setCandidateTechnicianIds(latest.getCandidateTechnicianIds());
        }
        log.setFinalTechnicianId(techId);
        log.setDispatchResult(3); // 3 已拒绝
        dispatchLogMapper.insert(log);
        return MassageResult.success(toDto(order));
    }

    /** 是否属于某单派单候选/绑定技师（越权校验用） */
    private boolean isCandidateForOrder(Order order, Long techId) {
        if (techId.equals(order.getTechnicianId())) {
            return true;
        }
        List<DispatchLog> logs = dispatchLogMapper.selectList(new LambdaQueryWrapper<DispatchLog>()
                .eq(DispatchLog::getOrderId, order.getId()).eq(DispatchLog::getIsDeleted, 0));
        for (DispatchLog dl : logs) {
            if (parseCandidates(dl.getCandidateTechnicianIds()).contains(techId)
                    || (dl.getFinalTechnicianId() != null && dl.getFinalTechnicianId().equals(techId))) {
                return true;
            }
        }
        return false;
    }

    // ---------- BI 看板（F1） ----------

    @Override
    public MassageResult<DashboardSummaryDTO> dashboardSummary() {
        return MassageResult.success(dashboardService.summary());
    }

    @Override
    public MassageResult<List<TrendPointDTO>> dashboardTrend(Integer days) {
        return MassageResult.success(dashboardService.trend(days));
    }

    @Override
    public MassageResult<List<CityHeatDTO>> dashboardCityHeat(Integer top) {
        return MassageResult.success(dashboardService.cityHeat(top));
    }

    @Override
    public MassageResult<List<FunnelDTO>> dashboardFunnel() {
        return MassageResult.success(dashboardService.funnel());
    }

    /** 评价图片：URL 列表 → 逗号分隔存储（去空、去重、≤9 张） */
    private String joinImgUrls(List<String> urls) {
        if (urls == null || urls.isEmpty()) {
            return null;
        }
        return urls.stream().filter(StringUtils::hasText).distinct().limit(9)
                .collect(Collectors.joining(","));
    }

    /** 评价图片：逗号分隔 → URL 列表 */
    private List<String> splitImgUrls(String imgUrls) {
        if (!StringUtils.hasText(imgUrls)) {
            return Collections.emptyList();
        }
        return Arrays.stream(imgUrls.split(",")).filter(StringUtils::hasText).toList();
    }

    private ReviewDTO toReviewDto(Review review) {
        ReviewDTO dto = new ReviewDTO();
        dto.setId(review.getId());
        dto.setOrderId(review.getOrderId());
        dto.setTechnicianId(review.getTechnicianId());
        dto.setUserId(review.getUserId());
        dto.setScore(review.getScore());
        dto.setContent(review.getContent());
        dto.setImgUrls(splitImgUrls(review.getImgUrls()));
        dto.setIsAnonymous(review.getIsAnonymous());
        dto.setCreateTime(review.getCreateTime());
        return dto;
    }

    /** 订单存在性校验 */
    /** 加钟子单联动完成：父单服务完成时，已支付的加钟子单（已接单 2）直接置已完成(8)并结算 */
    private void completeExtendChildren(Long parentOrderId) {
        List<Order> children = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .eq(Order::getParentOrderId, parentOrderId)
                .eq(Order::getOrderType, 3)
                .eq(Order::getOrderStatus, 2)
                .eq(Order::getIsDeleted, 0));
        for (Order child : children) {
            child.setOrderStatus(8);
            child.setCompleteTime(LocalDateTime.now());
            child.setFinishTime(LocalDateTime.now());
            orderMapper.updateById(child);
            fundFlowService.unfreeze(child);
            commissionService.settle(child);
            log.info("加钟子单随父单完成 childOrderId={} parentOrderId={}", child.getId(), parentOrderId);
        }
    }

    private Order getOrder(Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Order order = orderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(MassageResultCode.ORDER_NOT_FOUND);
        }
        return order;
    }

    /** 优惠券试算（E1）：校验该券对用户可用（未用/未过期/门槛≤金额），返回优惠金额 */
    private BigDecimal calcCouponDiscount(Long userId, Long couponId, BigDecimal amount) {
        if (userId == null || userId <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "使用优惠券请先登录");
        }
        List<UserCouponDTO> usable = opsFeignFacade.listUsableUserCoupons(userId, amount).getData();
        UserCouponDTO target = usable.stream()
                .filter(c -> c.getId().equals(couponId)).findFirst().orElse(null);
        if (target == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "优惠券不可用");
        }
        if (target.getCouponType() != null && target.getCouponType() == 3) {
            // 折扣券：优惠 = 金额×(1-折扣率)
            BigDecimal rate = target.getValue() == null ? BigDecimal.ZERO : target.getValue();
            return amount.multiply(BigDecimal.ONE.subtract(rate)).setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal v = target.getValue() == null ? BigDecimal.ZERO : target.getValue();
        return v.min(amount).setScale(2, RoundingMode.HALF_UP);
    }

    /** 取消/退款归还优惠券（幂等，按 used_order_id 找回置回未用） */
    private void releaseOrderCoupon(Long orderId) {
        try {
            CouponReleaseReq req = new CouponReleaseReq();
            req.setOrderId(orderId);
            opsFeignFacade.releaseCoupon(req);
        } catch (Exception e) {
            log.warn("归还优惠券失败 orderId={} msg={}", orderId, e.getMessage());
        }
    }

    /** 订单 + 下单用户信息（演示 Feign 跨服务调用；非契约端点，显式标注全路径） */
    @GetMapping("/order/{id}/with-user")
    public MassageResult<OrderWithUserVO> getOrderWithUser(@PathVariable("id") Long id) {
        OrderDTO order = getOrderById(id).getData();
        // 经 Feign 调 user-service：lb://user-service -> Nacos 注册实例 -> 随机负载均衡
        MassageResult<UserDTO> userResult = userFeignFacade.getUserById(order.getUserId());
        if (!userResult.isSuccess() || userResult.getData() == null) {
            throw new BusinessException(MassageResultCode.USER_NOT_FOUND);
        }
        OrderWithUserVO vo = new OrderWithUserVO();
        vo.setOrder(order);
        vo.setUser(userResult.getData());
        return MassageResult.success(vo);
    }

    /** 服务项目存在且上架 */
    private ServiceItemDTO getOnShelfItem(Long serviceItemId) {
        MassageResult<ServiceItemDTO> result = technicianFeignFacade.getItemById(serviceItemId);
        if (!result.isSuccess() || result.getData() == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "服务项目不存在");
        }
        ServiceItemDTO item = result.getData();
        if (item.getStatus() == null || item.getStatus() != 1) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "服务项目已下架，不可下单");
        }
        return item;
    }

    /** 自选技师：已审核通过 */
    private TechnicianDTO getAuditedTechnician(Long technicianId) {
        MassageResult<TechnicianDTO> result = technicianFeignFacade.getById(technicianId);
        if (!result.isSuccess() || result.getData() == null) {
            throw new BusinessException(MassageResultCode.TECHNICIAN_NOT_FOUND);
        }
        TechnicianDTO tech = result.getData();
        if (tech.getStatus() == null || tech.getStatus() != 1) {
            throw new BusinessException(MassageResultCode.TECHNICIAN_NOT_AUDITED);
        }
        return tech;
    }

    @Override
    public MassageResult<List<FundFlowDTO>> fundFlows(Long id) {
        getOrder(id);
        List<FundFlowDTO> dtos = fundFlowService.listByOrder(id).stream()
                .map(this::toFundFlowDto)
                .collect(Collectors.toList());
        return MassageResult.success(dtos);
    }

    @Override
    public MassageResult<BigDecimal> settleSummary(Long technicianId) {
        return MassageResult.success(commissionService.sumTechnician(technicianId));
    }

    @Override
    public MassageResult<RefundApplicationDTO> refundApply(Long id, RefundApplyReq req) {
        if (req == null || req.getUserId() == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Order order = getOrder(id);
        RefundApplication app = refundService.apply(order, req.getUserId(), req.getReason(), req.getAmount());
        return MassageResult.success(toRefundDto(app, order.getOrderNo()));
    }

    @Override
    public MassageResult<RefundApplicationDTO> refundAudit(Long id, RefundAuditReq req) {
        if (req == null || !StringUtils.hasText(req.getAction())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        RefundApplication app = refundService.audit(id, req.getAction(),
                req.getAuditorId(), req.getAuditorName(), req.getAuditRemark());
        return MassageResult.success(toRefundDto(app, null));
    }

    @Override
    public MassageResult<RefundPageResult> pageRefunds(Integer status, Integer page, Integer size) {
        var result = refundService.page(status, page, size);
        RefundPageResult out = new RefundPageResult();
        out.setTotal(result.getTotal());
        out.setList(result.getRecords().stream()
                .map(a -> toRefundDto(a, null))
                .collect(Collectors.toList()));
        return MassageResult.success(out);
    }

    @Override
    public MassageResult<RefundApplicationDTO> getRefundApplication(Long id) {
        getOrder(id);
        RefundApplication app = refundService.getByOrder(id);
        return MassageResult.success(app == null ? null : toRefundDto(app, null));
    }

    @Override
    public MassageResult<FinanceSummaryDTO> financeSummary() {
        return MassageResult.success(financeService.summary());
    }

    @Override
    public MassageResult<ReconcileResultDTO> financeReconcile() {
        return MassageResult.success(financeService.reconcile());
    }

    private RefundApplicationDTO toRefundDto(RefundApplication app, String orderNo) {
        RefundApplicationDTO dto = new RefundApplicationDTO();
        dto.setId(app.getId());
        dto.setOrderId(app.getOrderId());
        dto.setOrderNo(orderNo);
        dto.setUserId(app.getUserId());
        dto.setTechnicianId(app.getTechnicianId());
        dto.setAmount(app.getAmount());
        dto.setReason(app.getReason());
        dto.setStatus(app.getStatus());
        dto.setAuditName(app.getAuditName());
        dto.setAuditTime(app.getAuditTime());
        dto.setAuditRemark(app.getAuditRemark());
        dto.setCreateTime(app.getCreateTime());
        return dto;
    }

    private FundFlowDTO toFundFlowDto(FundFlow flow) {
        FundFlowDTO dto = new FundFlowDTO();
        dto.setId(flow.getId());
        dto.setOrderId(flow.getOrderId());
        dto.setUserId(flow.getUserId());
        dto.setTechnicianId(flow.getTechnicianId());
        dto.setFlowType(flow.getFlowType());
        dto.setAmount(flow.getAmount());
        dto.setBalance(flow.getBalance());
        dto.setRemark(flow.getRemark());
        dto.setCreateTime(flow.getCreateTime());
        return dto;
    }

    private OrderDTO toDto(Order order) {
        OrderDTO dto = new OrderDTO();
        dto.setId(order.getId());
        dto.setOrderNo(order.getOrderNo());
        dto.setUserId(order.getUserId());
        dto.setTechnicianId(order.getTechnicianId());
        dto.setStoreId(order.getStoreId());
        dto.setServiceItemId(order.getServiceItemId());
        dto.setServiceName(order.getServiceName());
        dto.setCategoryId(order.getCategoryId());
        dto.setDurationMin(order.getDurationMin());
        dto.setCityCode(order.getCityCode());
        dto.setOrderType(order.getOrderType());
        dto.setParentOrderId(order.getParentOrderId());
        dto.setBookDate(order.getBookDate());
        dto.setBookStart(order.getBookStart());
        dto.setBookEnd(order.getBookEnd());
        dto.setAddressSnapshot(order.getAddressSnapshot());
        dto.setContactName(order.getContactName());
        dto.setContactPhone(order.getContactPhone());
        dto.setTotalAmount(order.getTotalAmount());
        dto.setCouponAmount(order.getCouponAmount());
        dto.setPayAmount(order.getPayAmount());
        dto.setCommissionRatio(order.getCommissionRatio());
        dto.setOrderStatus(order.getOrderStatus());
        dto.setPayStatus(order.getPayStatus());
        dto.setPayTime(order.getPayTime());
        dto.setTransactionNo(order.getTransactionNo());
        dto.setCancelReason(order.getCancelReason());
        dto.setCancelTime(order.getCancelTime());
        dto.setCancelFee(order.getCancelFee());
        dto.setRefundStatus(order.getRefundStatus());
        dto.setRefundAmount(order.getRefundAmount());
        dto.setRefundTime(order.getRefundTime());
        dto.setEvaluateStatus(order.getEvaluateStatus());
        dto.setCompleteTime(order.getCompleteTime());
        dto.setFinishTime(order.getFinishTime());
        dto.setRemark(order.getRemark());
        dto.setCreateTime(order.getCreateTime());
        return dto;
    }
}
