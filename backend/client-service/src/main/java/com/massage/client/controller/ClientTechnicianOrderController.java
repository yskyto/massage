package com.massage.client.controller;

import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import com.massage.technician.api.TechnicianFeignFacade;
import com.massage.technician.api.vo.response.TechnicianDTO;
import com.massage.trade.api.TradeFeignFacade;
import com.massage.trade.api.dto.AdminOrderPageResult;
import com.massage.trade.api.dto.OrderDTO;
import com.massage.trade.api.dto.request.ExtendReq;
import com.massage.trade.api.dto.request.FulfillReq;
import com.massage.trade.api.dto.request.PayAckReq;
import com.massage.trade.api.dto.request.LocationReportReq;
import com.massage.trade.api.dto.request.RejectReq;
import com.massage.trade.api.dto.request.TechnicianOrdersReq;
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

import java.util.Set;

/**
 * 技师端订单聚合接口（client-service BFF）：
 * 待接单列表 / 接单 / 拒单 / 履约节点 / GPS 上报 / 结算池。
 * 身份链路（G 阶段重构，与 ClientTechnicianController 同链路）：技师独立登录 → 技师 JWT
 * → technician-service resolve 解析 technicianId，不再依赖 C 端登录态反查手机号。
 * 接单走独立接口（服务端注入技师 ID 并完成候选校验）；履约 BFF 禁止 accept，节点由前端驱动。
 */
@RestController
@RequestMapping("/client/technician")
@RequiredArgsConstructor
public class ClientTechnicianOrderController {

    private final TechnicianFeignFacade technicianFeignFacade;
    private final TradeFeignFacade tradeFeignFacade;

    /** 履约 BFF 允许的节点（accept 走独立接口；finish_service 直达待评价） */
    private static final Set<String> FULFILL_EVENTS = Set.of("depart", "arrive", "start_service", "finish_service");

    /** 待接单 / 进行中 / 历史订单 */
    @GetMapping("/orders")
    public MassageResult<AdminOrderPageResult> orders(
            @RequestParam("statusGroup") String statusGroup,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        TechnicianDTO technician = requireTechnician(auth);
        TechnicianOrdersReq req = new TechnicianOrdersReq();
        req.setTechnicianId(technician.getId());
        req.setStatusGroup(statusGroup);
        req.setPage(page);
        req.setSize(size);
        return tradeFeignFacade.pageTechnicianOrders(req);
    }

    /** 接单（智能派单单校验候选名单；自选单校验绑定） */
    @PostMapping("/order/{id}/accept")
    public MassageResult<OrderDTO> accept(
            @PathVariable("id") Long id,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        TechnicianDTO technician = requireTechnician(auth);
        FulfillReq req = new FulfillReq();
        req.setEventType("accept");
        req.setTechnicianId(technician.getId());
        return tradeFeignFacade.fulfill(id, req);
    }

    /** 拒单（仅待接单；自选单本人 / 智能单候选技师） */
    @PostMapping("/order/{id}/reject")
    public MassageResult<OrderDTO> reject(
            @PathVariable("id") Long id,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        TechnicianDTO technician = requireTechnician(auth);
        RejectReq req = new RejectReq();
        req.setTechnicianId(technician.getId());
        return tradeFeignFacade.rejectOrder(id, req);
    }

    /** 履约节点上报：depart / arrive / start_service / finish_service（服务端注入技师 ID） */
    @PostMapping("/order/{id}/fulfill")
    public MassageResult<OrderDTO> fulfill(
            @PathVariable("id") Long id,
            @RequestBody FulfillReq body,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        TechnicianDTO technician = requireTechnician(auth);
        if (body == null || !FULFILL_EVENTS.contains(body.getEventType())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "仅支持 depart/arrive/start_service/finish_service");
        }
        FulfillReq req = new FulfillReq();
        req.setEventType(body.getEventType());
        req.setEventDesc(body.getEventDesc());
        req.setTechnicianId(technician.getId());
        return tradeFeignFacade.fulfill(id, req);
    }

    /** GPS 坐标上报（履途中定时上报；服务端注入技师 ID 并校验订单归属） */
    @PostMapping("/order/{id}/location")
    public MassageResult<Void> reportLocation(
            @PathVariable("id") Long id,
            @RequestBody LocationReportReq body,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        TechnicianDTO technician = requireTechnician(auth);
        if (body == null || body.getLat() == null || body.getLng() == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        LocationReportReq req = new LocationReportReq();
        req.setLat(body.getLat());
        req.setLng(body.getLng());
        req.setTechnicianId(technician.getId());
        return tradeFeignFacade.reportLocation(id, req);
    }

    /** 订单详情（技师维度，含地址/联系人快照；履约结束后仍可查历史） */
    @GetMapping("/order/{id}")
    public MassageResult<OrderDTO> detail(
            @PathVariable("id") Long id,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        TechnicianDTO technician = requireTechnician(auth);
        MassageResult<OrderDTO> result = tradeFeignFacade.getOrderById(id);
        OrderDTO order = result.getData();
        if (order == null || !technician.getId().equals(order.getTechnicianId())) {
            throw new BusinessException(MassageResultCode.FORBIDDEN.getCode(), "无权查看该订单");
        }
        return result;
    }

    /** 加钟：服务中订单追加时长（技师端发起）→ 生成加钟子订单并自动支付（mock，用户在场景中） */
    @PostMapping("/order/{id}/extend")
    public MassageResult<OrderDTO> extend(
            @PathVariable("id") Long id,
            @RequestBody ExtendReq body,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        TechnicianDTO technician = requireTechnician(auth);
        if (body == null || body.getAddMinutes() == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        ExtendReq req = new ExtendReq();
        req.setAddMinutes(body.getAddMinutes());
        req.setTechnicianId(technician.getId());
        MassageResult<OrderDTO> child = tradeFeignFacade.extendOrder(id, req);
        if (!child.isSuccess() || child.getData() == null) {
            throw new BusinessException(MassageResultCode.ERROR.getCode(), child.getMessage());
        }
        // 加钟子单自动支付（mock）：支付确认 + 冻结 + 父单时长顺延，一次完成
        return tradeFeignFacade.payAck(child.getData().getId(), new PayAckReq());
    }

    /** 结算池余额（已完成订单解冻合计；D1 全额口径，D2 分佣接入后按净得拆分） */
    @GetMapping("/settle-summary")
    public MassageResult<java.math.BigDecimal> settleSummary(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        TechnicianDTO technician = requireTechnician(auth);
        return tradeFeignFacade.settleSummary(technician.getId());
    }

    // ==================== 私有辅助（与 ClientTechnicianController 同链路） ====================

    /** 技师 JWT → 技师档案（technician-service 验签解析；网关已做第一层验签） */
    private TechnicianDTO requireTechnician(String auth) {
        Long technicianId = requireTechnicianId(auth);
        MassageResult<TechnicianDTO> result = technicianFeignFacade.getById(technicianId);
        if (!result.isSuccess() || result.getData() == null) {
            throw new BusinessException(MassageResultCode.UNAUTHORIZED);
        }
        return result.getData();
    }

    private Long requireTechnicianId(String auth) {
        MassageResult<Long> result = technicianFeignFacade.resolveTechnicianId(auth);
        if (!result.isSuccess() || result.getData() == null) {
            throw new BusinessException(MassageResultCode.UNAUTHORIZED);
        }
        return result.getData();
    }
}
