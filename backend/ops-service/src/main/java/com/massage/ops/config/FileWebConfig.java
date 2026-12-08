package com.massage.ops.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

/**
 * 本地文件静态访问（无 OSS 临时方案）。
 * 将上传目录（massage.upload-dir，与 admin-service 共享）映射为 /uploads/** 静态资源，
 * 经网关 /uploads/** → ops-service 对外提供图片访问。
 * 生产环境接入 OSS 后，本映射可移除，图片改走 OSS CDN。
 */
@Configuration
public class FileWebConfig implements WebMvcConfigurer {

    /** 文件物理存储根目录（来自公共配置 common.yml） */
    @Value("${massage.upload-dir}")
    private String uploadDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // toUri() 生成 file:///.../ 形式，末尾自带斜杠，保证资源定位拼接正确
        String location = Paths.get(uploadDir).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/uploads/**").addResourceLocations(location);
    }
}
