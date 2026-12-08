package com.massage.user.api.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * user-service-api 自动配置：消费方仅需依赖本包，
 * 启动即自动扫描并注册 user-service-api 根包内的 Feign 客户端，无需显式 @EnableFeignClients。
 */
@AutoConfiguration
@EnableFeignClients(basePackages = "com.massage.user.api")
public class UserApiAutoConfiguration {
}
