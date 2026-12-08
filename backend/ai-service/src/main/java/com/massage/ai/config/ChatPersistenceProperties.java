package com.massage.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 会话记忆持久化配置（前缀 massage.ai.chat.persistence）：
 * MySQL 为权威存储，Redis 为热缓存；本开关控制对话结束后的异步落库。
 */
@Data
@ConfigurationProperties(prefix = "massage.ai.chat.persistence")
public class ChatPersistenceProperties {

    /** 是否开启异步落库（需先执行 ai-service/sql/ai_chat.sql 建库建表；默认关，连上 MySQL 后打开） */
    private boolean enabled = false;

    /** 异步落库线程池（写库失败不得阻塞主链路） */
    private int asyncCorePoolSize = 2;
    private int asyncMaxPoolSize = 4;
    private int asyncQueueCapacity = 1000;
}
