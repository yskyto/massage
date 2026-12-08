package com.massage.admin.auth;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 管理端接口权限声明（配合 {@link AdminAuthInterceptor} 统一拦截）：
 * - value 为空串：仅要求已登录（不校验具体权限点）
 * - value 为权限点编码：要求会话拥有该权限点，否则 403
 * - 方法无注解（类也无注解）：视为公开接口（如登录），不拦截
 */
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequirePerm {

    /** 权限点编码；空串表示仅需登录 */
    String value() default "";
}
