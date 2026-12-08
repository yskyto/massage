package com.massage.ops;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 运营服务：代理商、营销、消息、文件（原 agent + marketing + message + file）
 * 服务发现：依赖 nacos-discovery 自动注册/发现（无需 @EnableDiscoveryClient）
 */
@SpringBootApplication
public class OpsServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OpsServiceApplication.class, args);
    }
}
