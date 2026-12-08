package com.massage.admin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 管理端聚合服务（BFF）：后台管理平台的统一入口。
 * 职责：管理员会话与 RBAC 角色权限校验、跨功能服务运营数据聚合、BI 看板数据。
 * Feign 客户端由 4 个功能服务的 api 包自动配置注册，无需 @EnableFeignClients。
 * 服务发现：依赖 nacos-discovery 自动注册/发现（无需 @EnableDiscoveryClient）
 */
@SpringBootApplication
public class AdminServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AdminServiceApplication.class, args);
    }
}
