package com.massage.user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 用户与认证：C 端注册登录、实名认证、地址管理、RBAC 权限（原 user + auth）
 * 服务发现：依赖 nacos-discovery 自动注册/发现（无需 @EnableDiscoveryClient）
 */
@SpringBootApplication
public class UserServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(UserServiceApplication.class, args);
    }
}
