package com.massage.trade.api;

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
import com.massage.trade.api.dto.request.PayAckReq;
import com.massage.trade.api.dto.request.PricePreviewReq;
import com.massage.trade.api.dto.request.RefundApplyReq;
import com.massage.trade.api.dto.request.RefundAuditReq;
import com.massage.trade.api.dto.request.ReviewSubmitReq;
import com.massage.trade.api.dto.request.RejectReq;
import com.massage.trade.api.dto.request.TechnicianOrdersReq;
import com.massage.trade.api.dto.request.UserOrdersReq;
import com.massage.trade.api.dto.TrendPointDTO;
import com.massage.trade.api.dto.response.PricePreviewVO;
import com.massage.trade.api.dto.response.ReviewPageResult;
import com.massage.trade.api.dto.response.TrackPointDTO;
import com.massage.common.result.MassageResult;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 交易服务 RPC 契约门面：服务间调用（Feign 代理）与实现方（TradeFacadeImpl）共用本接口。
 * 路径与签名唯一来源于本接口注解；实现方 implements 本接口即被 Spring MVC 注册同一映射，
 * 类上无需再写 @RequestMapping。
 */
@FeignClient(name = "trade-service", contextId = "tradeServiceClient")
public interface TradeFeignFacade {

    /** 按 ID 查询订单（内部路径不含 /api：网关 /api/{service}/** StripPrefix=2 剥掉 /api 与服务名两级） */
    @GetMapping("/order/{id}")
    MassageResult<OrderDTO> getOrderById(@PathVariable("id") Long id);

    /**
     * 管理端订单分页（数据权限过滤：cityCodes null=全部 / 空=空页 / 非空=按集合过滤）
     */
    @PostMapping("/admin/orders/page")
    MassageResult<AdminOrderPageResult> pageAdminOrders(@RequestBody AdminOrderPageReq req);

    /** 价格试算（下单前展示；优惠券 E 阶段接入后加扣减层） */
    @PostMapping("/order/price/preview")
    MassageResult<PricePreviewVO> previewPrice(@RequestBody PricePreviewReq req);

    /** 创建订单（technicianId 空 = 智能派单；价格按服务原价，券后置） */
    @PostMapping("/order/create")
    MassageResult<OrderDTO> createOrder(@RequestBody OrderCreateReq req);

    /** 支付成功确认（模拟微信回调；D 阶段替换为真实回调处理器） */
    @PostMapping("/order/{id}/pay-ack")
    MassageResult<OrderDTO> payAck(@PathVariable("id") Long id, @RequestBody PayAckReq req);

    /** 履约节点上报（accept/depart/arrive/start_service/finish_service，驱动状态机 + 写履约流水） */
    @PostMapping("/order/{id}/fulfill")
    MassageResult<OrderDTO> fulfill(@PathVariable("id") Long id, @RequestBody FulfillReq req);

    /** 取消订单（按窗口规则 N/P 计算违约金；服务中及之后不可取消） */
    @PostMapping("/order/{id}/cancel")
    MassageResult<OrderDTO> cancelOrder(@PathVariable("id") Long id, @RequestBody CancelReq req);

    /**
     * 加钟：服务中(5)订单追加时长 → 生成加钟子订单（order_type=3, parent_order_id=父单）待支付。
     * 子单支付后累加父单时长；父单 finish_service 时子单一并完成并结算。
     * 归属校验：technicianId 非空须等于父单技师，userId 非空须等于父单用户。
     */
    @PostMapping("/order/{id}/extend")
    MassageResult<OrderDTO> extendOrder(@PathVariable("id") Long id, @RequestBody ExtendReq req);

    /** 技师 GPS 坐标上报（履途中定时上报：Redis Geo 存实时坐标 + 轨迹落库） */
    @PostMapping("/order/{id}/location")
    MassageResult<Void> reportLocation(@PathVariable("id") Long id, @RequestBody LocationReportReq req);

    /** 订单轨迹查询（按上报时间升序） */
    @GetMapping("/order/{id}/track")
    MassageResult<java.util.List<TrackPointDTO>> queryTrack(@PathVariable("id") Long id);

    /** 智能派单（幂等：已派单拒绝；候选/推单技师落 t_dispatch_log，接单走 fulfill accept 校验候选） */
    @PostMapping("/order/{id}/dispatch")
    MassageResult<OrderDTO> dispatch(@PathVariable("id") Long id);

    /** 提交评价（仅待评价 7 可评；幂等：同订单仅可评价一次；提交后订单 7→8 已完成 + evaluateStatus=1） */
    @PostMapping("/order/{id}/review")
    MassageResult<ReviewDTO> submitReview(@PathVariable("id") Long id, @RequestBody ReviewSubmitReq req);

    /** 查询订单评价（未评价返回 data=null） */
    @GetMapping("/order/{id}/review")
    MassageResult<ReviewDTO> getOrderReview(@PathVariable("id") Long id);

    /** 技师评价分页（C 端技师主页评价列表，按创建时间倒序） */
    @GetMapping("/review/technician/{technicianId}")
    MassageResult<ReviewPageResult> pageTechnicianReviews(@PathVariable("technicianId") Long technicianId,
                                                          @RequestParam(value = "page", required = false) Integer page,
                                                          @RequestParam(value = "size", required = false) Integer size);

    /** 用户订单分页（C 端"我的订单"：按 userId + 可选状态筛选，倒序） */
    @PostMapping("/orders/mine")
    MassageResult<AdminOrderPageResult> pageUserOrders(@RequestBody UserOrdersReq req);

    /** 技师维度订单分页（技师端工作台：待接单/进行中/历史） */
    @PostMapping("/order/technician/orders")
    MassageResult<AdminOrderPageResult> pageTechnicianOrders(@RequestBody TechnicianOrdersReq req);

    /** 拒单（仅待接单；自选单仅本人、智能单仅候选技师） */
    @PostMapping("/order/{id}/reject")
    MassageResult<OrderDTO> rejectOrder(@PathVariable("id") Long id, @RequestBody RejectReq req);

    /** 订单资金流水（担保冻结/解冻/退款审计，按时间升序；D1） */
    @GetMapping("/order/{id}/fund-flows")
    MassageResult<java.util.List<FundFlowDTO>> fundFlows(@PathVariable("id") Long id);

    /** 技师结算池合计（D2 起按分佣净得口径累加） */
    @GetMapping("/technician/{technicianId}/settle-summary")
    MassageResult<java.math.BigDecimal> settleSummary(@PathVariable("technicianId") Long technicianId);

    /** 用户发起退款申请（仅 7 待评价/8 已完成；同订单仅一条待审核；D3） */
    @PostMapping("/order/{id}/refund-apply")
    MassageResult<RefundApplicationDTO> refundApply(@PathVariable("id") Long id, @RequestBody RefundApplyReq req);

    /** 平台审核退款单（approve → 售后退款+分佣冲正+订单11；reject → 驳回；D3） */
    @PostMapping("/refund/{id}/audit")
    MassageResult<RefundApplicationDTO> refundAudit(@PathVariable("id") Long id, @RequestBody RefundAuditReq req);

    /** 退款单分页（管理端；status 空 = 全部） */
    @GetMapping("/refund/page")
    MassageResult<RefundPageResult> pageRefunds(@RequestParam(value = "status", required = false) Integer status,
                                                @RequestParam(value = "page", required = false) Integer page,
                                                @RequestParam(value = "size", required = false) Integer size);

    /** 订单退款申请（用户端；无则 data=null） */
    @GetMapping("/order/{id}/refund-application")
    MassageResult<RefundApplicationDTO> getRefundApplication(@PathVariable("id") Long id);

    /** 财务汇总（D4：平台营收/技师结算/订单与退款统计） */
    @GetMapping("/finance/summary")
    MassageResult<FinanceSummaryDTO> financeSummary();

    /** 资金守恒对账 + 微信对账 mock（D4） */
    @GetMapping("/finance/reconcile")
    MassageResult<ReconcileResultDTO> financeReconcile();

    // ---------- BI 看板（F1） ----------

    /** 概览汇总：订单量/GMV（全量 + 今日 + 昨日） */
    @GetMapping("/dashboard/summary")
    MassageResult<DashboardSummaryDTO> dashboardSummary();

    /** 近 N 天趋势：每日订单量 + GMV */
    @GetMapping("/dashboard/trend")
    MassageResult<java.util.List<TrendPointDTO>> dashboardTrend(@RequestParam(value = "days", required = false, defaultValue = "7") Integer days);

    /** 城市热力：按城市聚合订单量 + GMV（Top N） */
    @GetMapping("/dashboard/city-heat")
    MassageResult<java.util.List<CityHeatDTO>> dashboardCityHeat(@RequestParam(value = "top", required = false, defaultValue = "10") Integer top);

    /** 订单漏斗：下单 → 支付 → 接单 → 完成 */
    @GetMapping("/dashboard/funnel")
    MassageResult<java.util.List<FunnelDTO>> dashboardFunnel();
}
