package com.massage.web.health;

import com.massage.common.result.MassageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 服务健康检查接口：GET /health 返回 HTTP 200 + Result 成功体。
 * 由 HealthAutoConfiguration 自动装配，所有引入 massage-web 的服务自动获得。
 */
@RestController
public class HealthController {

    @GetMapping("/health")
    public MassageResult<Void> health() {
        return MassageResult.success();
    }
}
