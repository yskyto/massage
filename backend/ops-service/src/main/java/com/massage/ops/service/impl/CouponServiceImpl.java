package com.massage.ops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import com.massage.ops.api.dto.CouponPageResult;
import com.massage.ops.api.dto.CouponSaveReq;
import com.massage.ops.api.dto.CouponTemplateDTO;
import com.massage.ops.entity.CouponTemplate;
import com.massage.ops.entity.UserCoupon;
import com.massage.ops.mapper.CouponTemplateMapper;
import com.massage.ops.mapper.UserCouponMapper;
import com.massage.ops.service.CouponService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 优惠券模板服务实现
 */
@Service
@RequiredArgsConstructor
public class CouponServiceImpl implements CouponService {

    private static final int STATUS_ON = 1;
    private static final int STATUS_OFF = 0;

    private final CouponTemplateMapper couponTemplateMapper;
    private final UserCouponMapper userCouponMapper;

    @Override
    public CouponPageResult page(Integer status, Integer page, Integer size) {
        Page<CouponTemplate> p = new Page<>(page == null || page < 1 ? 1 : page,
                size == null || size < 1 ? 10 : size);
        LambdaQueryWrapper<CouponTemplate> w = new LambdaQueryWrapper<CouponTemplate>()
                .eq(CouponTemplate::getIsDeleted, 0)
                .eq(status != null, CouponTemplate::getStatus, status)
                .orderByDesc(CouponTemplate::getId);
        couponTemplateMapper.selectPage(p, w);
        CouponPageResult res = new CouponPageResult();
        res.setTotal(p.getTotal());
        res.setList(p.getRecords().stream().map(this::toDto).collect(Collectors.toList()));
        return res;
    }

    @Override
    public List<CouponTemplateDTO> listClaimable() {
        LocalDateTime now = LocalDateTime.now();
        return couponTemplateMapper.selectList(new LambdaQueryWrapper<CouponTemplate>()
                        .eq(CouponTemplate::getIsDeleted, 0)
                        .eq(CouponTemplate::getStatus, STATUS_ON)
                        .le(CouponTemplate::getValidFrom, now)
                        .ge(CouponTemplate::getValidTo, now)
                        .orderByAsc(CouponTemplate::getId))
                .stream().map(t -> {
                    CouponTemplateDTO dto = toDto(t);
                    long claimed = claimedCount(t.getId());
                    dto.setClaimedCount(claimed);
                    return dto;
                }).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CouponTemplateDTO create(CouponSaveReq req) {
        validate(req);
        CouponTemplate t = new CouponTemplate();
        apply(req, t);
        couponTemplateMapper.insert(t);
        return toDto(t);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CouponTemplateDTO update(Long id, CouponSaveReq req) {
        CouponTemplate t = getEntity(id);
        validate(req);
        apply(req, t);
        couponTemplateMapper.updateById(t);
        return toDto(t);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        CouponTemplate t = getEntity(id);
        t.setIsDeleted(1);
        couponTemplateMapper.updateById(t);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CouponTemplateDTO updateStatus(Long id, Integer status) {
        if (status == null || (status != STATUS_ON && status != STATUS_OFF)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "状态仅支持 1启用/0停用");
        }
        CouponTemplate t = getEntity(id);
        t.setStatus(status);
        couponTemplateMapper.updateById(t);
        return toDto(t);
    }

    @Override
    public long claimedCount(Long templateId) {
        Long n = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getIsDeleted, 0).eq(UserCoupon::getTemplateId, templateId));
        return n == null ? 0 : n;
    }

    private void validate(CouponSaveReq req) {
        if (req == null || !StringUtils.hasText(req.getName())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "券名称必填");
        }
        if (req.getCouponType() == null || (req.getCouponType() != 1 && req.getCouponType() != 2 && req.getCouponType() != 3)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "券类型仅支持 1新人券/2满减券/3折扣券");
        }
        if (req.getValue() == null || req.getValue().signum() <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "面额/折扣率必填且大于 0");
        }
        if (req.getValidFrom() == null || req.getValidTo() == null || req.getValidTo().isBefore(req.getValidFrom())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "有效期不正确");
        }
        if (req.getTotalCount() != null && req.getTotalCount() < 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "发放总量不能为负");
        }
    }

    private void apply(CouponSaveReq req, CouponTemplate t) {
        t.setName(req.getName());
        t.setCouponType(req.getCouponType());
        t.setValue(req.getValue());
        t.setThreshold(req.getThreshold() == null ? BigDecimal.ZERO : req.getThreshold());
        t.setTotalCount(req.getTotalCount() == null ? 0 : req.getTotalCount());
        t.setPerUserLimit(req.getPerUserLimit() == null ? 1 : req.getPerUserLimit());
        t.setValidFrom(req.getValidFrom());
        t.setValidTo(req.getValidTo());
        t.setStatus(req.getStatus() == null ? STATUS_OFF : req.getStatus());
        t.setRemark(req.getRemark());
    }

    private CouponTemplate getEntity(Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        CouponTemplate t = couponTemplateMapper.selectById(id);
        if (t == null || t.getIsDeleted() != null && t.getIsDeleted() == 1) {
            throw new BusinessException(MassageResultCode.ERROR.getCode(), "优惠券模板不存在");
        }
        return t;
    }

    private CouponTemplateDTO toDto(CouponTemplate t) {
        CouponTemplateDTO dto = new CouponTemplateDTO();
        dto.setId(t.getId());
        dto.setName(t.getName());
        dto.setCouponType(t.getCouponType());
        dto.setValue(t.getValue());
        dto.setThreshold(t.getThreshold());
        dto.setTotalCount(t.getTotalCount());
        dto.setPerUserLimit(t.getPerUserLimit());
        dto.setValidFrom(t.getValidFrom());
        dto.setValidTo(t.getValidTo());
        dto.setStatus(t.getStatus());
        dto.setRemark(t.getRemark());
        return dto;
    }
}
