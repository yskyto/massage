package com.massage.ai.config;

import com.alibaba.csp.sentinel.cluster.ClusterStateManager;
import com.alibaba.csp.sentinel.cluster.client.config.ClusterClientAssignConfig;
import com.alibaba.csp.sentinel.cluster.client.config.ClusterClientConfig;
import com.alibaba.csp.sentinel.cluster.client.config.ClusterClientConfigManager;
import com.alibaba.csp.sentinel.datasource.ReadableDataSource;
import com.alibaba.csp.sentinel.datasource.nacos.NacosDataSource;
import com.alibaba.csp.sentinel.init.InitExecutor;
import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import com.alibaba.csp.sentinel.slots.block.ClusterRuleConstant;
import com.alibaba.csp.sentinel.slots.block.flow.ClusterFlowConfig;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * Sentinel 对接配置（对接本地 Dashboard：127.0.0.1:8858）：
 * <ol>
 *   <li>启动时注册 transport：project.name + dashboard + api-port → 上报本地控制台（用户已部署，勿重复启动）</li>
 *   <li>加载并发流控规则：Nacos 数据源（热更新，需 Nacos 就绪）或代码默认规则（兜底）</li>
 *   <li>集群模式开关：clusterEnabled=true 时连接 Token Server 做全局并发（需单独部署 Token Server，见 README）</li>
 * </ol>
 */
@Configuration
@EnableConfigurationProperties(SentinelProperties.class)
@RequiredArgsConstructor
@Slf4j
public class SentinelConfig {

    private final ObjectMapper objectMapper;

    @Bean
    public ApplicationRunner sentinelInitializer(SentinelProperties props) {
        return args -> {
            // 1. transport 注册 Dashboard（sentinel-transport-simple-http 在 classpath 时 InitExecutor 自动拉起）
            if (StringUtils.hasText(props.getDashboardServer())) {
                System.setProperty("project.name", "ai-service");
                System.setProperty("csp.sentinel.dashboard.server", props.getDashboardServer());
                System.setProperty("csp.sentinel.api.port", String.valueOf(props.getApiPort()));
                log.info("Sentinel 对接 Dashboard: {} (api-port={})", props.getDashboardServer(), props.getApiPort());
            }
            InitExecutor.doInit();

            // 2. 集群模式：连接 Token Server（全局并发）；失败仅告警，回退本地模式
            if (props.isClusterEnabled()) {
                try {
                    ClusterClientConfigManager.applyNewAssignConfig(new ClusterClientAssignConfig(
                            props.getTokenServerHost(), props.getTokenServerPort()));
                    ClusterClientConfigManager.applyNewConfig(new ClusterClientConfig());
                    ClusterStateManager.setToClient();
                    log.info("Sentinel 集群客户端已连接 Token Server: {}:{}", props.getTokenServerHost(), props.getTokenServerPort());
                } catch (Exception e) {
                    log.warn("Sentinel 集群客户端初始化失败，回退本地模式: {}", e.getMessage());
                }
            }

            // 3. 规则加载：Nacos 数据源（热更新）优先；未启用则代码默认规则兜底
            FlowRule defaultRule = buildFlowRule(props);
            if (props.getNacos().isEnabled()) {
                try {
                    ReadableDataSource<String, List<FlowRule>> ds = new NacosDataSource<>(
                            props.getNacos().getServerAddr(),
                            props.getNacos().getGroup(),
                            props.getNacos().getDataId(),
                            source -> {
                                try {
                                    return objectMapper.readValue(source, new TypeReference<List<FlowRule>>() {
                                    });
                                } catch (Exception e) {
                                    throw new IllegalArgumentException("Sentinel FlowRule JSON 解析失败: " + e.getMessage(), e);
                                }
                            });
                    FlowRuleManager.loadRules(List.of(defaultRule)); // 数据源就绪前先兜底
                    FlowRuleManager.register2Property(ds.getProperty());
                    log.info("Sentinel 规则数据源已注册 Nacos: dataId={} group={} namespace={}",
                            props.getNacos().getDataId(), props.getNacos().getGroup(), props.getNacos().getNamespace());
                } catch (Exception e) {
                    log.warn("Sentinel Nacos 数据源初始化失败，使用默认规则: {}", e.getMessage());
                    FlowRuleManager.loadRules(List.of(defaultRule));
                }
            } else {
                FlowRuleManager.loadRules(List.of(defaultRule));
            }
            log.info("Sentinel 并发流控规则已加载: resource={} grade=THREAD count={} clusterMode={}",
                    defaultRule.getResource(), defaultRule.getCount(), defaultRule.isClusterMode());
        };
    }

    /** 并发流控规则：FLOW_GRADE_THREAD（并发调用数），本地=每实例 / 集群=全局 */
    private FlowRule buildFlowRule(SentinelProperties props) {
        FlowRule rule = new FlowRule();
        rule.setResource(props.getResource());
        rule.setGrade(RuleConstant.FLOW_GRADE_THREAD);
        rule.setCount(props.getConcurrency());
        rule.setClusterMode(props.isClusterEnabled());
        if (props.isClusterEnabled()) {
            ClusterFlowConfig config = new ClusterFlowConfig();
            config.setFlowId(props.getClusterFlowId());
            // 全局阈值：按 Token Server 汇总的全局并发数判断，而非单机
            config.setThresholdType(ClusterRuleConstant.FLOW_THRESHOLD_GLOBAL);
            rule.setClusterConfig(config);
        }
        return rule;
    }
}
