package com.massage.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 网关服务：统一入口、路由分发、鉴权、限流、多端区分
 * 服务发现：依赖 nacos-discovery 自动注册/发现（无需 @EnableDiscoveryClient）
 */
@SpringBootApplication
public class ApiGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
