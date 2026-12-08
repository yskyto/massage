package com.massage.ai.controller.cost;

import com.massage.ai.config.CostProperties;
import com.massage.ai.service.cost.CostBillService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * token 成本账单查询端点（P2-3，运营/管理视角）：
 * <ul>
 *   <li>GET /ai/cost/summary?days=7：按天聚合（请求数 / 输入输出 token / 估算成本 / 回复来源分布）</li>
 *   <li>GET /ai/cost/recent?limit=50：最近明细（时间 / 会话 / 模型 / 来源 / token / 成本）</li>
 *   <li>鉴权：Header X-Cost-Token，与 eval 端点风格一致（白名单 /api/ai-service/ai/cost/**）</li>
 * </ul>
 */
@RestController
@RequestMapping("/ai/cost")
@RequiredArgsConstructor
public class CostController {

    private final CostBillService costBillService;
    private final CostProperties costProperties;

    @GetMapping("/summary")
    public Map<String, Object> summary(@RequestParam(defaultValue = "7") int days,
                                       @RequestHeader(value = "X-Cost-Token", required = false) String token) {
        Map<String, Object> resp = new HashMap<>();
        if (!costProperties.getAdminToken().equals(token)) {
            resp.put("code", 401);
            resp.put("message", "未授权访问成本账单");
            resp.put("success", false);
            return resp;
        }
        resp.put("code", 0);
        resp.put("message", "success");
        resp.put("success", true);
        resp.put("data", costBillService.summary(Math.min(Math.max(days, 1), 30)));
        return resp;
    }

    @GetMapping("/recent")
    public Map<String, Object> recent(@RequestParam(defaultValue = "50") int limit,
                                      @RequestHeader(value = "X-Cost-Token", required = false) String token) {
        Map<String, Object> resp = new HashMap<>();
        if (!costProperties.getAdminToken().equals(token)) {
            resp.put("code", 401);
            resp.put("message", "未授权访问成本账单");
            resp.put("success", false);
            return resp;
        }
        resp.put("code", 0);
        resp.put("message", "success");
        resp.put("success", true);
        resp.put("data", costBillService.recent(Math.min(Math.max(limit, 1), 200)));
        return resp;
    }
}
