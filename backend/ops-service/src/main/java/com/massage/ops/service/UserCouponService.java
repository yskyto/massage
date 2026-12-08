package com.massage.ops.service;

import com.massage.ops.api.dto.UserCouponDTO;

import java.math.BigDecimal;
import java.util.List;

/**
 * 用户优惠券服务：领取 / 我的券 / 下单选券 / 下单占用 / 取消退款归还
 */
public interface UserCouponService {

    /** 领取（幂等：同一模板同一用户仅可领 perUserLimit 次） */
    UserCouponDTO claim(Long templateId, Long userId);

    /** 我的券（status 为空查全部；查询时懒标记过期） */
    List<UserCouponDTO> myCoupons(Long userId, Integer status);

    /** 下单选券（未用 + 未过期 + 门槛 ≤ 金额；返回可抵扣金额信息） */
    List<UserCouponDTO> listUsable(Long userId, BigDecimal amount);

    /** 下单占用（幂等：同订单重复占用直接返回） */
    void use(Long couponId, Long userId, Long orderId);

    /** 取消/退款归还（幂等；归还时已过期则标记过期） */
    void release(Long orderId);

    /** 计算优惠金额（满减=min(value, amount)；折扣=amount×(1-value) 四舍五入到分） */
    BigDecimal calcDiscount(UserCouponDTO coupon, BigDecimal amount);
}
