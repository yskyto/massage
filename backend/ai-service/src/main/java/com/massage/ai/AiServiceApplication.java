package com.massage.ai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 客服智能体服务：C 端在线客服 Agent（Spring AI 2.0 + 阿里云百炼兼容模式）。
 * <p>职责：会话管理（ChatMemory）、工具调用（@Tool → Feign 各功能服务）、转人工兜底。
 * 登录态：网关第一层 JWT 验签（C 端用户公钥域），服务内第二层会话校验（user-service）。
 * Feign 客户端由 4 个功能服务 api 包自动配置注册，无需 @EnableFeignClients。
 */
@SpringBootApplication
public class AiServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiServiceApplication.class, args);
    }
}
