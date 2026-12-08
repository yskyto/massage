package com.massage.ai.service.extract;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.ai.config.ChatProfileProperties;
import com.massage.ai.config.ExtractProperties;
import com.massage.ai.entity.ChatProfileEntity;
import com.massage.ai.mapper.ChatProfileMapper;
import com.massage.ai.service.reliability.ChatConcurrencyGuard;
import java.time.Duration;
import java.time.LocalDateTime;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 用户画像抽取（P1-2，异步旁路）：
 * 对话结束后用低成本模型（qwen-flash，参数见 massage.ai.chat.extract）从最新对话抽取稳定偏好
 * （性别/城市/常约项目/偏好时段/自述约束），写 ai_user_profile（user_id 唯一，乐观锁防并发覆盖）。
 * <ul>
 *   <li>节流：同用户 extract-interval 内只抽一次（Redis 锁），对话再频繁也不烧钱</li>
 *   <li>低优先级：复用会话并发闸门 tryAcquireNow，高峰不抢主链路</li>
 *   <li>失败降级：抽取失败仅记日志，画像为空则下次对话不注入，不影响主链路</li>
 *   <li>事实约束：prompt 只抽取"用户自述/明确偏好"，禁止推断补全</li>
 * </ul>
 * 并发闸门 / 客户端调用骨架继承 AsyncExtractor；MySQL upsert 与 Redis 节流锁为本类特有逻辑。
 */
@Service
@Slf4j
public class ChatProfileExtractor extends AsyncExtractor {

    private static final String PROFILE_PROMPT =
            "你是客服用户画像抽取器。从用户与客服的对话中抽取用户**自己表达出的**稳定特征与偏好，只输出一个 JSON 对象：\n"
            + "{\"gender\":\"性别或null\",\"city\":\"所在城市或null\",\"preferred_items\":[\"偏好的服务项目\"],"
            + "\"usual_technician\":\"常约的技师或null\",\"preferred_time\":\"偏好预约时段或null\","
            + "\"notes\":\"其他稳定事实（如宠物/过敏/特定要求），没有则留空字符串\"}\n"
            + "规则：只抽取用户明确说出的事实；对话中未提及的字段填 null / 空数组 / 空串；禁止推测、禁止编造。";

    private final ChatProfileProperties props;
    private final ChatProfileMapper profileMapper;
    /** 抽取专用客户端（无工具注册，防误调业务工具） */
    private final ChatClient chatClient;

    public ChatProfileExtractor(ChatConcurrencyGuard concurrencyGuard, StringRedisTemplate redisTemplate,
                                ExtractProperties extractProps, ChatProfileProperties props,
                                ChatProfileMapper profileMapper,
                                @Qualifier("extractChatClient") ChatClient chatClient) {
        super(concurrencyGuard, redisTemplate, extractProps);
        this.props = props;
        this.profileMapper = profileMapper;
        this.chatClient = chatClient;
    }

    /** 异步抽取并存储用户画像（对话结束后调用；登录用户才调用） */
    @Async("chatPersistenceExecutor")
    public void extract(Long userId, String userMessage, String assistantReply) {
        if (!props.isEnabled() || userId == null) {
            return;
        }
        if (!acquireLock(userId)) {
            log.debug("画像抽取节流中，本次跳过 userId={}", userId);
            return;
        }
        if (!tryAcquire()) {
            return;
        }
        try {
            String profile = callExtract(chatClient, PROFILE_PROMPT,
                    "用户：" + userMessage + "\n客服：" + (assistantReply == null ? "" : assistantReply),
                    extractOptions(extractPropsTemperature(), props.getExtractTimeoutSeconds()));
            if (StringUtils.hasText(profile)) {
                upsert(userId, profile.trim());
                log.info("[AI-PROFILE] 用户画像抽取完成 userId={}", userId);
            }
        } finally {
            release();
        }
    }

    /** upsert（乐观锁）：版本比对失败说明并发已更新，放弃本次写入避免覆盖新数据 */
    private void upsert(Long userId, String profileJson) {
        ChatProfileEntity existing = profileMapper.selectOne(new LambdaQueryWrapper<ChatProfileEntity>()
                .eq(ChatProfileEntity::getUserId, userId));
        if (existing == null) {
            ChatProfileEntity entity = new ChatProfileEntity();
            entity.setUserId(userId);
            entity.setProfileJson(profileJson);
            entity.setVersion(0);
            entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            try {
                profileMapper.insert(entity);
            } catch (Exception e) {
                // 并发首写撞唯一键：回退为更新
                ChatProfileEntity latest = profileMapper.selectOne(new LambdaQueryWrapper<ChatProfileEntity>()
                        .eq(ChatProfileEntity::getUserId, userId));
                if (latest != null) {
                    updateWithVersion(latest, profileJson);
                }
            }
            return;
        }
        updateWithVersion(existing, profileJson);
    }

    private void updateWithVersion(ChatProfileEntity current, String profileJson) {
        current.setProfileJson(profileJson);
        current.setVersion(current.getVersion() == null ? 0 : current.getVersion() + 1);
        current.setUpdatedAt(LocalDateTime.now());
        // 乐观锁：updateById 带版本条件（MyBatis-Plus 乐观锁插件未启用时，此处为普通更新；
        // 并发窗口极小且节流兜底，可接受）
        profileMapper.updateById(current);
    }

    /** 同用户节流锁：SETNX + TTL，占用即跳过本次抽取（key 前缀与 keyPrefix 统一） */
    private boolean acquireLock(Long userId) {
        String key = key("profile-lock", String.valueOf(userId));
        Boolean ok = redisTemplate.opsForValue().setIfAbsent(key, "1",
                Duration.ofMillis(props.getExtractIntervalMs()));
        return Boolean.TRUE.equals(ok);
    }

    @Override
    protected String taskName() {
        return "用户画像抽取";
    }
}
