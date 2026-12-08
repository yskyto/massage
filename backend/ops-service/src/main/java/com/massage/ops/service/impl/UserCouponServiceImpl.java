package com.massage.ops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import com.massage.ops.api.dto.UserCouponDTO;
import com.massage.ops.entity.CouponTemplate;
import com.massage.ops.entity.UserCoupon;
import com.massage.ops.mapper.CouponTemplateMapper;
import com.massage.ops.mapper.UserCouponMapper;
import com.massage.ops.service.UserCouponService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 用户优惠券服务实现：领取快照 + 占用/归还状态机（0未用→1已用→归还回0；过期置2）
 */
@Service
@RequiredArgsConstructor
public class UserCouponServiceImpl implements UserCouponService {

    private static final int STATUS_UNUSED = 0;
    private static final int STATUS_USED = 1;
    private static final int STATUS_EXPIRED = 2;

    private final UserCouponMapper userCouponMapper;
    private final CouponTemplateMapper couponTemplateMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserCouponDTO claim(Long templateId, Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "用户未登录");
        }
        CouponTemplate t = couponTemplateMapper.selectById(templateId);
        LocalDateTime now = LocalDateTime.now();
        if (t == null || t.getIsDeleted() != null && t.getIsDeleted() == 1) {
            throw new BusinessException(MassageResultCode.ERROR.getCode(), "优惠券不存在");
        }
        if (t.getStatus() != 1) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "该优惠券已停止发放");
        }
        if (now.isBefore(t.getValidFrom()) || now.isAfter(t.getValidTo())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "不在领取有效期");
        }
        // 总量控制
        if (t.getTotalCount() != null && t.getTotalCount() > 0) {
            Long claimed = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                    .eq(UserCoupon::getIsDeleted, 0).eq(UserCoupon::getTemplateId, templateId));
            if (claimed != null && claimed >= t.getTotalCount()) {
                throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "该优惠券已被领完");
            }
        }
        // 每人限领（含已用/过期/未用）
        int limit = t.getPerUserLimit() == null || t.getPerUserLimit() <= 0 ? 1 : t.getPerUserLimit();
        Long mine = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getIsDeleted, 0).eq(UserCoupon::getTemplateId, templateId).eq(UserCoupon::getUserId, userId));
        if (mine != null && mine >= limit) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "已达每人限领数量");
        }
        UserCoupon uc = new UserCoupon();
        uc.setTemplateId(t.getId());
        uc.setUserId(userId);
        uc.setName(t.getName());
        uc.setCouponType(t.getCouponType());
        uc.setValue(t.getValue());
        uc.setThreshold(t.getThreshold() == null ? BigDecimal.ZERO : t.getThreshold());
        uc.setValidFrom(t.getValidFrom());
        uc.setValidTo(t.getValidTo());
        uc.setStatus(STATUS_UNUSED);
        userCouponMapper.insert(uc);
        return toDto(uc);
    }

    @Override
    public List<UserCouponDTO> myCoupons(Long userId, Integer status) {
        if (userId == null || userId <= 0) {
            return List.of();
        }
        LocalDateTime now = LocalDateTime.now();
        LambdaQueryWrapper<UserCoupon> w = new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getIsDeleted, 0)
                .eq(UserCoupon::getUserId, userId)
                .eq(status != null, UserCoupon::getStatus, status)
                .orderByDesc(UserCoupon::getId);
        List<UserCoupon> list = userCouponMapper.selectList(w);
        // 懒过期：未用且已过期的置 2
        list.stream().filter(uc -> uc.getStatus() == STATUS_UNUSED && uc.getValidTo().isBefore(now))
                .forEach(uc -> {
                    uc.setStatus(STATUS_EXPIRED);
                    userCouponMapper.updateById(uc);
                });
        if (status != null && status == STATUS_UNUSED) {
            list.removeIf(uc -> uc.getStatus() == STATUS_EXPIRED);
        }
        return list.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    public List<UserCouponDTO> listUsable(Long userId, BigDecimal amount) {
        if (userId == null || userId <= 0) {
            return List.of();
        }
        LocalDateTime now = LocalDateTime.now();
        return userCouponMapper.selectList(new LambdaQueryWrapper<UserCoupon>()
                        .eq(UserCoupon::getIsDeleted, 0)
                        .eq(UserCoupon::getUserId, userId)
                        .eq(UserCoupon::getStatus, STATUS_UNUSED)
                        .le(UserCoupon::getValidFrom, now)
                        .ge(UserCoupon::getValidTo, now))
                .stream().map(this::toDto)
                .filter(c -> c.getThreshold() == null || amount == null
                        || amount.compareTo(c.getThreshold()) >= 0)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void use(Long couponId, Long userId, Long orderId) {
        if (couponId == null || userId == null || orderId == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        UserCoupon uc = userCouponMapper.selectById(couponId);
        if (uc == null || uc.getIsDeleted() != null && uc.getIsDeleted() == 1) {
            throw new BusinessException(MassageResultCode.ERROR.getCode(), "优惠券不存在");
        }
        // 幂等：同订单已占用直接返回
        if (uc.getStatus() == STATUS_USED && orderId.equals(uc.getUsedOrderId())) {
            return;
        }
        if (!userId.equals(uc.getUserId())) {
            throw new BusinessException(MassageResultCode.FORBIDDEN.getCode(), "无权使用该优惠券");
        }
        if (uc.getStatus() != STATUS_UNUSED) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "优惠券不可用");
        }
        if (LocalDateTime.now().isAfter(uc.getValidTo())) {
            uc.setStatus(STATUS_EXPIRED);
            userCouponMapper.updateById(uc);
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "优惠券已过期");
        }
        uc.setStatus(STATUS_USED);
        uc.setUsedOrderId(orderId);
        uc.setUsedTime(LocalDateTime.now());
        userCouponMapper.updateById(uc);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void release(Long orderId) {
        if (orderId == null) {
            return;
        }
        List<UserCoupon> list = userCouponMapper.selectList(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getIsDeleted, 0)
                .eq(UserCoupon::getStatus, STATUS_USED)
                .eq(UserCoupon::getUsedOrderId, orderId));
        for (UserCoupon uc : list) {
            if (uc.getValidTo().isBefore(LocalDateTime.now())) {
                uc.setStatus(STATUS_EXPIRED);
            } else {
                uc.setStatus(STATUS_UNUSED);
            }
            uc.setUsedOrderId(null);
            uc.setUsedTime(null);
            userCouponMapper.updateById(uc);
        }
    }

    @Override
    public BigDecimal calcDiscount(UserCouponDTO coupon, BigDecimal amount) {
        if (coupon == null || amount == null || amount.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        if (coupon.getCouponType() != null && coupon.getCouponType() == 3) {
            // 折扣券：优惠 = amount×(1-value)
            BigDecimal rate = coupon.getValue() == null ? BigDecimal.ZERO : coupon.getValue();
            return amount.multiply(BigDecimal.ONE.subtract(rate)).setScale(2, RoundingMode.HALF_UP);
        }
        // 满减券/新人券：优惠 = min(value, amount)
        BigDecimal v = coupon.getValue() == null ? BigDecimal.ZERO : coupon.getValue();
        return v.min(amount).setScale(2, RoundingMode.HALF_UP);
    }

    private UserCouponDTO toDto(UserCoupon uc) {
        UserCouponDTO dto = new UserCouponDTO();
        dto.setId(uc.getId());
        dto.setTemplateId(uc.getTemplateId());
        dto.setUserId(uc.getUserId());
        dto.setName(uc.getName());
        dto.setCouponType(uc.getCouponType());
        dto.setValue(uc.getValue());
        dto.setThreshold(uc.getThreshold());
        dto.setValidFrom(uc.getValidFrom());
        dto.setValidTo(uc.getValidTo());
        dto.setStatus(uc.getStatus());
        dto.setUsedOrderId(uc.getUsedOrderId());
        dto.setUsedTime(uc.getUsedTime());
        return dto;
    }
}
