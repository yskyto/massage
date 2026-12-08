package com.massage.ai.tool;

import com.massage.common.result.MassageResult;
import com.massage.ops.api.OpsFeignFacade;
import com.massage.ops.api.dto.CouponTemplateDTO;
import com.massage.ops.api.dto.UserCouponDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 优惠券查询工具（只读）。
 * 可领活动为公开数据；"我的券"按登录用户上下文查询本人券，游客（userId=null）返回登录引导。
 */
@Component
@RequiredArgsConstructor
public class CouponQueryTool extends AbstractUserTool {

    /** 游客访问个人数据时的登录引导：作为工具返回值交 LLM 自然组织，而非异常中断 */
    private static final String LOGIN_GUIDE =
            "【需要登录】查询我的优惠券需要登录后才能使用。请用亲切的语气提示用户先登录（登录后可查看订单、优惠券等个人信息）。";

    private final OpsFeignFacade opsFeignFacade;

    /** 当前可领取的优惠券活动 */
    @Tool(name = "queryClaimableCoupons", description = "查询当前可领取的优惠券活动（名称/面额/使用门槛/有效期，最多展示 10 个）。用户问'有什么优惠/优惠券'时使用。")
    public String queryClaimableCoupons() {
        MassageResult<List<CouponTemplateDTO>> result = opsFeignFacade.listClaimableCoupons();
        if (!result.isSuccess() || result.getData() == null || result.getData().isEmpty()) {
            return "当前没有可领取的优惠券活动。";
        }
        List<CouponTemplateDTO> list = result.getData();
        StringBuilder sb = new StringBuilder("当前可领取的优惠券：\n");
        for (int i = 0; i < Math.min(list.size(), 10); i++) {
            CouponTemplateDTO c = list.get(i);
            sb.append(String.format("- %s：%s %.2f 元%s，有效期 %s ~ %s\n",
                    c.getName(), c.getCouponType() != null && c.getCouponType() == 1 ? "满" : "",
                    c.getValue(),
                    c.getThreshold() != null && c.getThreshold().compareTo(java.math.BigDecimal.ZERO) > 0
                            ? "（满 " + c.getThreshold() + " 可用）" : "",
                    c.getValidFrom(), c.getValidTo()));
        }
        if (list.size() > 10) {
            sb.append("- 等共 ").append(list.size()).append(" 个活动");
        }
        return sb.toString();
    }

    /** 当前用户自己的优惠券 */
    @Tool(name = "queryMyCoupons", description = "查询当前登录用户自己的优惠券列表（名称/面额/门槛/有效期/是否可用）。用户问'我的券/我有优惠券吗'时使用。")
    public String queryMyCoupons(ToolContext toolContext) {
        String loginGate = requireLogin(toolContext, LOGIN_GUIDE);
        if (loginGate != null) {
            return loginGate;
        }
        Long userId = currentUserId(toolContext);
        MassageResult<List<UserCouponDTO>> result = opsFeignFacade.listUserCoupons(userId, null);
        if (!result.isSuccess() || result.getData() == null || result.getData().isEmpty()) {
            return "您当前没有优惠券。";
        }
        LocalDateTime now = LocalDateTime.now();
        StringBuilder sb = new StringBuilder("您的优惠券：\n");
        int shown = 0;
        for (UserCouponDTO c : result.getData()) {
            if (shown++ >= 10) {
                break;
            }
            String state;
            if (c.getUsedOrderId() != null) {
                state = "已使用";
            } else if (c.getValidTo() != null && c.getValidTo().isBefore(now)) {
                state = "已过期";
            } else {
                state = "可用";
            }
            sb.append(String.format("- %s：%s %.2f 元（满 %s 可用），有效期 %s ~ %s，%s\n",
                    c.getName(), c.getCouponType() != null && c.getCouponType() == 1 ? "满" : "",
                    c.getValue(), c.getThreshold(),
                    c.getValidFrom(), c.getValidTo(), state));
        }
        return sb.toString();
    }
}
