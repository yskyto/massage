package com.massage.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * token 成本账单配置（P2-3，前缀 massage.ai.cost）：
 * <ul>
 *   <li>单价：元 / 百万 tokens（输入/输出），按模型区分；未配置的模型回落 default</li>
 *   <li>实际价格以阿里云百炼控制台最新报价为准，此处仅给量级默认值，改配置即可生效</li>
 *   <li>admin-token：账单查询端点鉴权（Header X-Cost-Token），避免游客/普通用户读到成本数据</li>
 * </ul>
 */
@Data
@Component
@ConfigurationProperties(prefix = "massage.ai.cost")
public class CostProperties {

    private String adminToken = "cost-token-2026";

    /** 模型单价（元/百万 tokens），key=模型名，value=input/output 单价 */
    private Map<String, ModelPrice> pricesPerMillion = new HashMap<>();

    /** 聚合明细保留天数 */
    private int retainDays = 7;

    @Data
    public static class ModelPrice {
        private double input = 0.8;
        private double output = 2.0;
    }

    /** 取模型单价；未配置走 default 回落 */
    public ModelPrice priceOf(String model) {
        if (model == null) {
            return pricesPerMillion.getOrDefault("default", defaultPrice());
        }
        ModelPrice p = pricesPerMillion.get(model);
        return p != null ? p : pricesPerMillion.getOrDefault("default", defaultPrice());
    }

    private ModelPrice defaultPrice() {
        ModelPrice p = new ModelPrice();
        p.setInput(0.8);
        p.setOutput(2.0);
        return p;
    }
}
