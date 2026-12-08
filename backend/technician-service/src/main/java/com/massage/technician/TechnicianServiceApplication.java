package com.massage.technician;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 技师与服务：入驻、资质审核、信用分、在线状态、服务项目（原 technician + service-item）
 * 服务发现：依赖 nacos-discovery 自动注册/发现（无需 @EnableDiscoveryClient）
 */
@SpringBootApplication
public class TechnicianServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TechnicianServiceApplication.class, args);
    }
}
