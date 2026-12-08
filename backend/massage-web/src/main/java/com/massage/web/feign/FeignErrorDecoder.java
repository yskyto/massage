package com.massage.web.feign;

import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import feign.Response;
import feign.codec.ErrorDecoder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Feign 调用失败解码器：下游服务业务异常（HTTP 4xx + MassageResult body）
 * 还原为 BusinessException，由全局异常处理器统一转成标准响应（避免被兜底成 500）。
 * 轻量解析 MassageResult JSON（code/message），不引入额外 JSON 依赖。
 */
@Slf4j
public class FeignErrorDecoder implements ErrorDecoder {

    private static final Pattern CODE_PATTERN = Pattern.compile("\"code\"\\s*:\\s*(-?\\d+)");
    private static final Pattern MESSAGE_PATTERN = Pattern.compile("\"message\"\\s*:\\s*\"([^\"]*)\"");

    @Override
    public Exception decode(String methodKey, Response response) {
        String body = readBody(response);
        int code = extractCode(body);
        String message = extractMessage(body);
        int status = response.status();
        if (code < 0 || !StringUtils.hasText(message)) {
            // 非 MassageResult 结构（如网关层错误页），退化为通用业务异常
            message = StringUtils.hasText(message) ? message
                    : ("调用 " + methodKey + " 失败，HTTP " + status + (StringUtils.hasText(body) ? "：" + body : ""));
            code = status == 401 ? MassageResultCode.UNAUTHORIZED.getCode()
                    : status == 403 ? MassageResultCode.FORBIDDEN.getCode()
                    : MassageResultCode.ERROR.getCode();
        }
        return new BusinessException(code, message);
    }

    private String readBody(Response response) {
        if (response == null || response.body() == null) {
            return "";
        }
        try (InputStream in = response.body().asInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.warn("读取 Feign 响应体失败: {}", e.getMessage());
            return "";
        }
    }

    private int extractCode(String body) {
        if (!StringUtils.hasText(body)) {
            return -1;
        }
        Matcher m = CODE_PATTERN.matcher(body);
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    private String extractMessage(String body) {
        if (!StringUtils.hasText(body)) {
            return null;
        }
        Matcher m = MESSAGE_PATTERN.matcher(body);
        return m.find() ? m.group(1) : null;
    }
}
