package com.massage.ai.tool;

import com.massage.trade.api.TradeFeignFacade;
import com.massage.trade.api.dto.AdminOrderPageResult;
import com.massage.trade.api.dto.OrderDTO;
import com.massage.trade.api.dto.request.UserOrdersReq;
import com.massage.common.result.MassageResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 订单查询工具（只读）。
 * 归属约束：userId 一律来自工具上下文（登录态或游客），订单数据只允许当前用户本人查看；
 * 游客（userId=null）返回登录引导文案，由 LLM 组织成自然语言引导登录。
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OrderQueryTool extends AbstractUserTool {

    /** 游客访问个人数据时的登录引导：作为工具返回值交 LLM 自然组织，而非异常中断 */
    private static final String LOGIN_GUIDE =
            "【需要登录】查询订单需要登录后才能使用。请用亲切的语气提示用户先登录（登录后可查看订单、优惠券等个人信息）。";

    /** 订单状态文案：0-11 与 PRD 一致 */
    private static final Map<Integer, String> STATUS_TEXT = Map.ofEntries(
            Map.entry(0, "待支付"), Map.entry(1, "待接单"), Map.entry(2, "已接单"), Map.entry(3, "技师出发"),
            Map.entry(4, "技师到达"), Map.entry(5, "服务中"), Map.entry(6, "服务完成"), Map.entry(7, "待评价"),
            Map.entry(8, "已完成"), Map.entry(9, "已取消"), Map.entry(10, "退款中"), Map.entry(11, "已退款"));

    private final TradeFeignFacade tradeFeignFacade;

    /** 查询当前用户自己的单个订单：订单号、状态、服务项目、金额、预约时间 */
    @Tool(name = "queryMyOrder", description = "查询当前登录用户自己的单个订单详情（订单号/状态/服务项目/金额/预约时间/技师）。用户报订单号或询问某个订单进度时使用。")
    public String queryMyOrder(@ToolParam(description = "订单 ID") Long orderId, ToolContext toolContext) {
        String loginGate = requireLogin(toolContext, LOGIN_GUIDE);
        if (loginGate != null) {
            return loginGate;
        }
        Long userId = currentUserId(toolContext);
        MassageResult<OrderDTO> result = tradeFeignFacade.getOrderById(orderId);
        if (!result.isSuccess() || result.getData() == null) {
            return "未查询到该订单（订单号可能不存在），请核实后重试。";
        }
        OrderDTO order = result.getData();
        if (!userId.equals(order.getUserId())) {
            return "抱歉，该订单不属于当前账号，无法查看。";
        }
        return String.format("订单 %s（ID %d）：状态「%s」；服务项目：%s（%d 分钟）；实付 %.2f 元；预约 %s %s-%s；%s",
                order.getOrderNo(), order.getId(), statusText(order.getOrderStatus()),
                order.getServiceName(), order.getDurationMin(), order.getPayAmount(),
                order.getBookDate(), order.getBookStart(), order.getBookEnd(),
                order.getTechnicianId() != null ? "技师 ID " + order.getTechnicianId() : "暂未派单");
    }

    /** 按状态查询当前用户自己的订单列表（最多 5 条） */
    @Tool(name = "queryMyOrders", description = "按状态查询当前登录用户自己的订单列表（最多返回 5 条）。状态为数字：0待支付 1待接单 2已接单 3技师出发 4技师到达 5服务中 6服务完成 7待评价 8已完成 9已取消 10退款中 11已退款，不传查询全部。用户问'我的订单/订单到哪了'时使用。")
    public String queryMyOrders(@ToolParam(description = "订单状态数字（0-11），不传查询全部") Integer orderStatus,
                                ToolContext toolContext) {
        String loginGate = requireLogin(toolContext, LOGIN_GUIDE);
        if (loginGate != null) {
            return loginGate;
        }
        Long userId = currentUserId(toolContext);
        UserOrdersReq req = new UserOrdersReq();
        req.setUserId(userId);
        req.setOrderStatus(orderStatus);
        req.setPage(1);
        req.setSize(5);
        MassageResult<AdminOrderPageResult> result = tradeFeignFacade.pageUserOrders(req);
        if (!result.isSuccess() || result.getData() == null
                || result.getData().getList() == null || result.getData().getList().isEmpty()) {
            return "当前没有符合条件的订单。";
        }
        StringBuilder sb = new StringBuilder("您的订单（最近 ")
                .append(result.getData().getList().size()).append(" 条）：\n");
        for (OrderDTO order : result.getData().getList()) {
            sb.append(String.format("- 订单 %s：%s | %s | 实付 %.2f 元\n",
                    order.getOrderNo(), statusText(order.getOrderStatus()),
                    order.getServiceName(), order.getPayAmount()));
        }
        return sb.toString();
    }

    /**
     * 登录门卫与当前用户提取已上提至 AbstractUserTool（requireLogin / currentUserId）。
     * 归属二次校验：Feign 返回后仍校验 order.getUserId() 归属当前用户，防跨用户数据泄漏。
     */
    static String statusText(Integer status) {
        return status == null ? "未知" : STATUS_TEXT.getOrDefault(status, "状态" + status);
    }
}
