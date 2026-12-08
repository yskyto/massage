package com.massage.client;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 客户端聚合服务（BFF）：C 端用户/技师端/代理商端的统一入口。
 * 职责：会话与登录态校验、端内权限、跨功能服务数据聚合。
 * Feign 客户端由 4 个功能服务的 api 包自动配置注册，无需 @EnableFeignClients。
 * 服务发现：依赖 nacos-discovery 自动注册/发现（无需 @EnableDiscoveryClient）
 */
@SpringBootApplication
public class ClientServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ClientServiceApplication.class, args);
    }
}
