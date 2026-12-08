package com.massage.common.result;

import lombok.Data;

import java.io.Serializable;

/**
 * 统一接口响应体（所有服务共用，核心三字段：code / data / message）
 *
 * @param <T> data 类型
 */
@Data
public class MassageResult<T> implements Serializable {

    /** 业务状态码：0 成功，非 0 失败（见 MassageResultCode） */
    private int code;

    /** 业务数据 */
    private T data;

    /** 提示信息 */
    private String message;

    public static <T> MassageResult<T> success() {
        return success(null);
    }

    public static <T> MassageResult<T> success(T data) {
        MassageResult<T> result = new MassageResult<>();
        result.setCode(MassageResultCode.SUCCESS.getCode());
        result.setData(data);
        result.setMessage(MassageResultCode.SUCCESS.getMessage());
        return result;
    }

    public static <T> MassageResult<T> error(String message) {
        return error(MassageResultCode.ERROR.getCode(), message);
    }

    public static <T> MassageResult<T> error(int code, String message) {
        MassageResult<T> result = new MassageResult<>();
        result.setCode(code);
        result.setMessage(message);
        return result;
    }

    public static <T> MassageResult<T> error(MassageResultCode resultCode) {
        return error(resultCode.getCode(), resultCode.getMessage());
    }

    public boolean isSuccess() {
        return this.code == MassageResultCode.SUCCESS.getCode();
    }
}
