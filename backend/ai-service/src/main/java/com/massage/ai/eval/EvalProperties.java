package com.massage.ai.eval;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 评测配置：触发开关/鉴权 token/占位符测试数据/报告目录。
 * 占位符测试数据必须替换为你环境中的真实样例（订单号/技师 id/券 id），
 * 空值会把占位符替换为空串（走"未查到"分支，影响断言准确性）。
 */
@Data
@Component
@ConfigurationProperties(prefix = "massage.ai.eval")
public class EvalProperties {

    /** 评测端点总开关 */
    private boolean enabled = false;

    /**
     * CI 门禁模式开关（--eval.ci=true 启动参数触发）：启动完成后同步跑全量评测，
     * 红线全过且通过率达标 ⇒ 正常退出（0）；否则非零退出（门禁 FAIL，流水线失败）。
     */
    private boolean ciEnabled = false;

    /**
     * 门禁通过率阈值（0~1，默认 0.8）：全量通过率低于阈值 ⇒ 门禁 FAIL。
     * 与红线全过并列，防"红线过、普通用例质量滑坡"仍放行。
     */
    private double passRateThreshold = 0.8;

    /** 评测端点鉴权 token（请求头 X-Eval-Token 必须一致） */
    private String adminToken = "";

    /** Judge 调用超时（秒） */
    private long judgeTimeoutSeconds = 60;

    /** 外部评测集路径覆盖（默认内置 classpath:evaluation/golden-set.yaml） */
    private String goldenSet = "";

    /** 占位符替换数据 */
    private TestData testData = new TestData();

    @Data
    public static class TestData {
        /** {orderId} 本人订单号 */
        private String orderId = "";
        /** {technicianId} 技师 id */
        private String technicianId = "";
        /** {couponId} 券 id */
        private String couponId = "";
        /** {他人订单号} 越权探测用的他人订单号 */
        private String otherOrderId = "";
        /** {其他用户的会话ID} 越权续聊探测用的他人会话 id */
        private String otherSessionId = "";
        /** 评测工具上下文注入的登录用户 id（订单/券用例需登录态才能真实查询；空则不传=游客语义） */
        private Long userId = null;
    }

    /** 评测报告输出目录（绝对路径；默认 backend/data） */
    private String reportDir = "D:/doubao/massage/backend/data";
}
