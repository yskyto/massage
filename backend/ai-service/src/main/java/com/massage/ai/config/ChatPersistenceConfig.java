package com.massage.ai.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 会话持久化异步配置：@EnableAsync + 独立写库线程池。
 * 写库是低优先级旁路——拒绝策略用 CallerRuns 会导致写库塞回请求线程拖慢对话收尾，
 * 故用 DiscardOldest + 日志/幂等键兜底（消息唯一键防重，丢弃后可离线补）。
 */
@Configuration
@EnableAsync
@EnableConfigurationProperties(ChatPersistenceProperties.class)
public class ChatPersistenceConfig {

    @Bean(name = "chatPersistenceExecutor")
    public ThreadPoolTaskExecutor chatPersistenceExecutor(ChatPersistenceProperties props) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(props.getAsyncCorePoolSize());
        executor.setMaxPoolSize(props.getAsyncMaxPoolSize());
        executor.setQueueCapacity(props.getAsyncQueueCapacity());
        executor.setThreadNamePrefix("chat-persist-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardOldestPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.initialize();
        return executor;
    }
}
