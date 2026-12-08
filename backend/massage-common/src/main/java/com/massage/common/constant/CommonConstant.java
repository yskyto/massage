package com.massage.common.constant;

/**
 * 全局业务常量
 */
public final class CommonConstant {

    private CommonConstant() {
    }

    /** 登录态请求头 */
    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_TECHNICIAN_ID = "X-Technician-Id";
    public static final String HEADER_AGENT_ID = "X-Agent-Id";

    /** 用户端 / 技师端 / 后台 多端标识 */
    public static final String CLIENT_TYPE_USER = "user";
    public static final String CLIENT_TYPE_TECHNICIAN = "technician";
    public static final String CLIENT_TYPE_ADMIN = "admin";

    /** 技师在线状态 */
    public static final int TECH_STATUS_OFFLINE = 0;
    public static final int TECH_STATUS_IDLE = 1;
    public static final int TECH_STATUS_BUSY = 2;

    /** 订单状态（与 t_order.order_status 一致） */
    public static final int ORDER_STATUS_UNPAID = 0;
    public static final int ORDER_STATUS_WAIT_ACCEPT = 1;
    public static final int ORDER_STATUS_ACCEPTED = 2;
    public static final int ORDER_STATUS_DEPART = 3;
    public static final int ORDER_STATUS_ARRIVE = 4;
    public static final int ORDER_STATUS_SERVING = 5;
    public static final int ORDER_STATUS_COMPLETED = 6;
    public static final int ORDER_STATUS_CANCELED = 7;
    public static final int ORDER_STATUS_REFUND = 8;

    /** 支付状态 */
    public static final int PAY_STATUS_UNPAID = 0;
    public static final int PAY_STATUS_PAID = 1;
    public static final int PAY_STATUS_REFUNDED = 2;

    /** Redis Key 前缀 */
    public static final String REDIS_TECH_GEO_KEY = "massage:tech:geo";
    public static final String REDIS_TECH_ONLINE_KEY = "massage:tech:online";
    public static final String REDIS_ORDER_LOCK_PREFIX = "massage:order:lock:";
    public static final String REDIS_USER_TOKEN_PREFIX = "massage:user:token:";
    public static final String REDIS_USER_SMS_PREFIX = "massage:user:sms:";
    public static final String REDIS_ADMIN_TOKEN_PREFIX = "massage:user:admin-token:";
}
