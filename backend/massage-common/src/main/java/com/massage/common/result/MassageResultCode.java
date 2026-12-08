package com.massage.common.result;

import lombok.Getter;

/**
 * 统一返回码
 */
@Getter
public enum MassageResultCode {

    SUCCESS(0, "成功"),
    ERROR(500, "系统繁忙，请稍后重试"),
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或登录已过期"),
    FORBIDDEN(403, "无权限访问"),
    NOT_FOUND(404, "资源不存在"),

    // 业务域：10xxx 用户、11xxx 技师、12xxx 订单、13xxx 支付结算、14xxx 派单、15xxx 评价
    USER_NOT_FOUND(10001, "用户不存在"),
    PHONE_ALREADY_REGISTERED(10002, "手机号已注册"),
    SMS_CODE_ERROR(10003, "验证码错误或已过期"),
    ADMIN_LOGIN_FAILED(10004, "用户名或密码错误"),

    TECHNICIAN_NOT_FOUND(11001, "技师不存在"),
    TECHNICIAN_NOT_AUDITED(11002, "技师未通过审核"),
    TECHNICIAN_OFFLINE(11003, "技师当前离线，无法接单"),
    TECHNICIAN_PHONE_EXISTS(11004, "该手机号已入驻技师"),
    TECHNICIAN_AUDIT_STATUS_ERROR(11005, "技师当前状态不允许该审核操作"),

    ORDER_NOT_FOUND(12001, "订单不存在"),
    ORDER_STATUS_ERROR(12002, "订单状态不允许该操作"),
    ORDER_TIMEOUT(12003, "订单已超时"),
    SERVICE_TIME_CONFLICT(12004, "所选时段技师已被预约"),

    PAYMENT_FAILED(13001, "支付失败"),
    SETTLE_FAILED(13002, "结算失败"),

    NO_AVAILABLE_TECHNICIAN(14001, "附近暂无空闲技师，请稍后再试"),

    REVIEW_ALREADY_EXISTS(15001, "该订单已评价");

    private final int code;
    private final String message;

    MassageResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
