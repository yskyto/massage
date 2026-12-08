package com.massage.web.exception;

import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器：统一兜底业务异常、参数校验异常与未知异常。
 * 仅依赖 spring-web 注解，MVC 服务与 WebFlux 网关均适用。
 * HTTP 语义：业务码命中标准状态码（400/401/403/404/500）时返回对应 HTTP 状态，
 * 其余业务码保持 HTTP 200 + 业务码（国内接口惯例）。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 业务异常：打印完整堆栈（含 cause 链路），定位到具体代码行；生产可凭日志级别治理 */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<MassageResult<Void>> handleBusinessException(BusinessException e) {
        log.warn("业务异常: code={}, message={}", e.getCode(), e.getMessage(), e);
        return build(e.getCode(), e.getMessage());
    }

    /** 请求体参数校验异常 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<MassageResult<Void>> handleMethodArgumentNotValid(MethodArgumentNotValidException e) {
        return handleFieldError(e.getBindingResult().getFieldError());
    }

    /** 表单参数绑定异常 */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<MassageResult<Void>> handleBindException(BindException e) {
        return handleFieldError(e.getBindingResult().getFieldError());
    }

    /** 参数异常：打印完整堆栈，定位到具体代码行 */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<MassageResult<Void>> handleIllegalArgumentException(IllegalArgumentException e) {
        log.warn("参数异常: {}", e.getMessage(), e);
        return build(MassageResultCode.BAD_REQUEST.getCode(), e.getMessage());
    }

    /** 未知异常兜底 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<MassageResult<Void>> handleException(Exception e) {
        // 静态资源 / 路由不存在：MVC 与 WebFlux 的 NoResourceFoundException 分属不同包，
        // 此处按类名匹配，避免给公共包引入 webmvc/webflux 依赖；返回 404 而非 500。
        if (e.getClass().getName().endsWith("NoResourceFoundException")) {
            log.warn("资源不存在: {}", e.getMessage());
            return build(MassageResultCode.NOT_FOUND.getCode(), MassageResultCode.NOT_FOUND.getMessage());
        }
        log.error("系统异常", e);
        return build(MassageResultCode.ERROR.getCode(), MassageResultCode.ERROR.getMessage());
    }

    private ResponseEntity<MassageResult<Void>> handleFieldError(FieldError fieldError) {
        String message = fieldError == null ? MassageResultCode.BAD_REQUEST.getMessage()
                : fieldError.getField() + " " + fieldError.getDefaultMessage();
        return build(MassageResultCode.BAD_REQUEST.getCode(), message);
    }

    /**
     * 业务码 → HTTP 状态映射：
     * 400/401/403/404/500 使用标准 HTTP 状态码；其他业务码（10xxx/11xxx/12xxx...）保持 HTTP 200。
     */
    private ResponseEntity<MassageResult<Void>> build(int code, String message) {
        HttpStatus status = HttpStatus.resolve(code);
        if (status == null) {
            status = HttpStatus.OK;
        }
        return ResponseEntity.status(status).body(MassageResult.error(code, message));
    }
}
