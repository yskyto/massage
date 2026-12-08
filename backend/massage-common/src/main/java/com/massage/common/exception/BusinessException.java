package com.massage.common.exception;

import com.massage.common.result.MassageResultCode;
import lombok.Getter;

/**
 * 业务异常：服务层主动抛出，由全局异常处理器统一转为响应
 */
@Getter
public class BusinessException extends RuntimeException {

    private final int code;

    public BusinessException(String message) {
        super(message);
        this.code = MassageResultCode.ERROR.getCode();
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BusinessException(MassageResultCode resultCode) {
        super(resultCode.getMessage());
        this.code = resultCode.getCode();
    }
}
