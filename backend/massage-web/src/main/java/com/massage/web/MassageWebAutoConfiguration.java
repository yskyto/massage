package com.massage.web;

import com.massage.web.exception.GlobalExceptionHandler;
import com.massage.web.feign.FeignErrorDecoder;
import com.massage.web.mybatis.MybatisMetaObjectHandler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * massage-web 统一自动配置入口：统一异常处理 + 健康检查 + MyBatis-Plus 公共字段填充 + Feign 错误解码。
 * 所有依赖 massage-web 的服务启动后自动生效（MVC / WebFlux 均适用）。
 */
@AutoConfiguration
@Import({GlobalExceptionHandler.class, com.massage.web.health.HealthAutoConfiguration.class})
public class MassageWebAutoConfiguration {

    /** 公共字段填充（BaseEntity createTime/updateTime），各服务统一复用 */
    @Bean
    public MybatisMetaObjectHandler mybatisMetaObjectHandler() {
        return new MybatisMetaObjectHandler();
    }

    /** Feign 失败解码：下游业务异常还原为 BusinessException（仅 Feign 客户端存在时生效） */
    @Bean
    public FeignErrorDecoder feignErrorDecoder() {
        return new FeignErrorDecoder();
    }
}
