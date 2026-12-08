package com.massage.user.auth;

import com.massage.common.constant.CommonConstant;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 短信验证码服务：开发期 mock（生成 6 位码存 Redis 并直接返回，方便联调）。
 * 正式版：替换为短信网关发送（阿里云/腾讯云 SMS），不再返回验证码。
 */
@Service
@RequiredArgsConstructor
public class SmsCodeService {

    private static final Duration SMS_TTL = Duration.ofMinutes(5);

    private final StringRedisTemplate redisTemplate;

    /** 发送验证码；mock 模式直接返回验证码（生产环境返回 null，改为短信下发） */
    public String send(String phone) {
        String code = String.format("%06d", ThreadLocalRandom.current().nextInt(1_000_000));
        redisTemplate.opsForValue().set(CommonConstant.REDIS_USER_SMS_PREFIX + phone, code, SMS_TTL);
        return code;
    }

    /** 校验验证码：正确则删除（一次性，防重放） */
    public boolean verify(String phone, String code) {
        if (phone == null || code == null) {
            return false;
        }
        String cached = redisTemplate.opsForValue().get(CommonConstant.REDIS_USER_SMS_PREFIX + phone);
        if (cached == null || !cached.equals(code)) {
            return false;
        }
        redisTemplate.delete(CommonConstant.REDIS_USER_SMS_PREFIX + phone);
        return true;
    }
}
