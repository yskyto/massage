package com.massage.ai.config;

import com.massage.ai.service.reliability.ChatConcurrencyGuard;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 阿里 Sentinel 对接配置（前缀 massage.ai.sentinel.*）。
 * 职责分层：Sentinel 管"全局并发调用数"（集群模式跨实例精确限流），
 * Semaphore（ChatConcurrencyGuard）管"单实例线程保护"——两者不重叠。
 */
@Data
@ConfigurationProperties(prefix = "massage.ai.sentinel")
public class SentinelProperties {

    /** Dashboard 地址（host:port）。用户本地已部署，监听 8858。留空则不上报 */
    private String dashboardServer = "127.0.0.1:8858";

    /** 客户端 API 端口（Sentinel transport 心跳/命令通道；被占用时自动 +1 递增） */
    private int apiPort = 8719;

    /** 流控资源名（LLM 调用并发闸门） */
    private String resource = "ai:chat:llm-call";

    /** 并发阈值：本地模式=每实例；集群模式=全局 */
    private int concurrency = 50;

    /** 集群流控开关：true 需要 Token Server 就绪（见 README 部署指引），false 走本地模式 */
    private boolean clusterEnabled = false;

    /** 集群流控规则全局唯一 flowId（dashboard/Nacos 中按此 ID 管理该规则） */
    private long clusterFlowId = 100L;

    /** 集群 Token Server 地址（clusterEnabled=true 时必填） */
    private String tokenServerHost = "127.0.0.1";
    private int tokenServerPort = 11181;

    /** Nacos 规则数据源（覆盖代码默认规则，支持热更新；Nacos 未就绪时留 false 用默认规则） */
    private Nacos nacos = new Nacos();

    @Data
    public static class Nacos {
        private boolean enabled = false;
        private String dataId = "ai-service-flow-rules";
        private String group = "DEFAULT_GROUP";
        private String namespace = "dev";
        private String serverAddr = "127.0.0.1:8848";
    }
}
