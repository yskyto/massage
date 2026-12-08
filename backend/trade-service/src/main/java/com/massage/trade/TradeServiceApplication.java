package com.massage.trade;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 交易服务：下单、支付结算、派单、评价（原 order + payment-settle + lbs-dispatch + review）
 * Feign 客户端由 user-service-api / trade-service-api 的自动配置注册，无需 @EnableFeignClients
 * 服务发现：依赖 nacos-discovery 自动注册/发现（无需 @EnableDiscoveryClient）
 * @EnableScheduling：派单超时兜底任务（DispatchEngine.cancelExpiredDispatch）
 */
@EnableScheduling
@SpringBootApplication
public class TradeServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TradeServiceApplication.class, args);
    }
}
