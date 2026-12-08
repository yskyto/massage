package com.massage.ai.config;

import io.lettuce.core.ClientOptions;
import io.lettuce.core.protocol.ProtocolVersion;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;

/**
 * Redis 客户端配置：强制 RESP2 协议。
 *
 * <p>背景：Lettuce 6.8.1 连接时自动协商到 RESP3（{@code ProtocolVersion.newestSupported() = RESP3}）。
 * Redis 8.0+ 的向量集命令（VADD / VSIM / VCARD / VREM）在 RESP3 下对 0/1 类返回使用布尔类型（{@code #t/#f}）、
 * 相似度分数使用 double 类型，而 Spring Data Redis 4 的 {@code IntegerOutput} / {@code ByteArrayOutput}
 * 等输出解码器不支持 {@code set(boolean)}（实测抛
 * {@code UnsupportedOperationException: ... Output does not support set(boolean)}，HTTP 端表现为 500）。
 * 强制 RESP2 后，这些命令按 integer / bulk string 返回，SDR 标准输出解码器可完整解码。
 *
 * <p>注：RAG 向量存储已改用 Qdrant（专用向量库，无协议层兼容问题）；本配置仍保留，
 * 使会话记忆（RedisChatMemoryRepository 的 Lua/读写命令）也稳定工作在 RESP2 上。
 */
@Configuration
public class RedisClientConfig {

    @Bean
    public LettuceClientConfiguration lettuceClientConfiguration() {
        return LettuceClientConfiguration.builder()
                .clientOptions(ClientOptions.builder()
                        .protocolVersion(ProtocolVersion.RESP2)
                        .build())
                .build();
    }
}
