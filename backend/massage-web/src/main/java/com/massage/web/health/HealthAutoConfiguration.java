package com.massage.web.health;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Import;

/**
 * 健康检查自动配置：任何依赖 massage-web 的服务启动后自动注册 GET /health。
 */
@AutoConfiguration
@Import(HealthController.class)
public class HealthAutoConfiguration {
}
