package com.massage.ops.facade;

import com.massage.ops.api.OpsFeignFacade;
import com.massage.ops.api.dto.BannerDTO;
import com.massage.ops.api.dto.BannerSaveReq;
import com.massage.ops.api.dto.CouponClaimReq;
import com.massage.ops.api.dto.CouponDTO;
import com.massage.ops.api.dto.CouponPageResult;
import com.massage.ops.api.dto.CouponReleaseReq;
import com.massage.ops.api.dto.CouponSaveReq;
import com.massage.ops.api.dto.CouponTemplateDTO;
import com.massage.ops.api.dto.CouponUseReq;
import com.massage.ops.api.dto.RegionDTO;
import com.massage.ops.api.dto.SeckillItemDTO;
import com.massage.ops.api.dto.SeckillSaveReq;
import com.massage.ops.api.dto.StatusSaveReq;
import com.massage.ops.api.dto.UserCouponDTO;
import com.massage.ops.service.BannerService;
import com.massage.ops.service.CouponService;
import com.massage.ops.service.RegionService;
import com.massage.ops.service.SeckillService;
import com.massage.ops.service.UserCouponService;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 运营服务内部 RPC 门面：implements OpsFeignFacade，路径/签名契约由接口单源定义，
 * Spring MVC 从接口继承映射（类上无需 @RequestMapping，方法上无需重复注解）。
 * 优惠券 getCouponById 为首页占位 mock（保留）；真券能力见 coupons/user-coupons 段。
 */
@RestController
@RequiredArgsConstructor
public class OpsFacadeImpl implements OpsFeignFacade {

    private final BannerService bannerService;
    private final RegionService regionService;
    private final SeckillService seckillService;
    private final CouponService couponService;
    private final UserCouponService userCouponService;

    @Override
    public MassageResult<CouponDTO> getCouponById(Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        // TODO 接入 t_coupon 表
        CouponDTO dto = new CouponDTO();
        dto.setId(id);
        dto.setName("新人立减 20 元");
        dto.setType(2);
        dto.setValue(new BigDecimal("20.00"));
        dto.setThreshold(new BigDecimal("99.00"));
        dto.setStatus(1);
        dto.setValidFrom(LocalDateTime.now().minusDays(30));
        dto.setValidTo(LocalDateTime.now().plusDays(335));
        return MassageResult.success(dto);
    }

    // ==================== 首页 Banner 运营位 ====================

    @Override
    public MassageResult<List<BannerDTO>> listBanners() {
        return MassageResult.success(bannerService.listAll());
    }

    @Override
    public MassageResult<List<BannerDTO>> listOnlineBanners() {
        return MassageResult.success(bannerService.listOnline());
    }

    @Override
    public MassageResult<BannerDTO> createBanner(BannerSaveReq req) {
        return MassageResult.success(bannerService.create(req));
    }

    @Override
    public MassageResult<BannerDTO> updateBanner(Long id, BannerSaveReq req) {
        return MassageResult.success(bannerService.update(id, req));
    }

    @Override
    public MassageResult<Void> deleteBanner(Long id) {
        bannerService.delete(id);
        return MassageResult.success(null);
    }

    @Override
    public MassageResult<BannerDTO> updateBannerStatus(Long id, StatusSaveReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return MassageResult.success(bannerService.updateStatus(id, req.getStatus()));
    }

    // ==================== 省市区县行政区划字典 ====================

    @Override
    public MassageResult<List<RegionDTO>> listRegionChildren(String parentCode) {
        return MassageResult.success(regionService.listChildren(parentCode));
    }

    @Override
    public MassageResult<RegionDTO> getRegionByCode(String code) {
        return MassageResult.success(regionService.getByCode(code));
    }

    @Override
    public MassageResult<List<RegionDTO>> listRegionsByLevel(Integer level) {
        return MassageResult.success(regionService.listByLevel(level));
    }

    // ==================== 限时秒杀配置 ====================

    @Override
    public MassageResult<List<SeckillItemDTO>> listSeckills() {
        return MassageResult.success(seckillService.listAll());
    }

    @Override
    public MassageResult<List<SeckillItemDTO>> listOnlineSeckills() {
        return MassageResult.success(seckillService.listOnline());
    }

    @Override
    public MassageResult<SeckillItemDTO> createSeckill(SeckillSaveReq req) {
        return MassageResult.success(seckillService.create(req));
    }

    @Override
    public MassageResult<SeckillItemDTO> updateSeckill(Long id, SeckillSaveReq req) {
        return MassageResult.success(seckillService.update(id, req));
    }

    @Override
    public MassageResult<Void> deleteSeckill(Long id) {
        seckillService.delete(id);
        return MassageResult.success(null);
    }

    @Override
    public MassageResult<SeckillItemDTO> updateSeckillStatus(Long id, StatusSaveReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return MassageResult.success(seckillService.updateStatus(id, req.getStatus()));
    }

    // ==================== 优惠券（E1） ====================

    @Override
    public MassageResult<CouponPageResult> pageCouponTemplates(Integer status, Integer page, Integer size) {
        return MassageResult.success(couponService.page(status, page, size));
    }

    @Override
    public MassageResult<List<CouponTemplateDTO>> listClaimableCoupons() {
        return MassageResult.success(couponService.listClaimable());
    }

    @Override
    public MassageResult<CouponTemplateDTO> createCouponTemplate(CouponSaveReq req) {
        return MassageResult.success(couponService.create(req));
    }

    @Override
    public MassageResult<CouponTemplateDTO> updateCouponTemplate(Long id, CouponSaveReq req) {
        return MassageResult.success(couponService.update(id, req));
    }

    @Override
    public MassageResult<Void> deleteCouponTemplate(Long id) {
        couponService.delete(id);
        return MassageResult.success(null);
    }

    @Override
    public MassageResult<CouponTemplateDTO> updateCouponTemplateStatus(Long id, StatusSaveReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return MassageResult.success(couponService.updateStatus(id, req.getStatus()));
    }

    @Override
    public MassageResult<UserCouponDTO> claimCoupon(Long id, CouponClaimReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        return MassageResult.success(userCouponService.claim(id, req.getUserId()));
    }

    @Override
    public MassageResult<List<UserCouponDTO>> listUserCoupons(Long userId, Integer status) {
        return MassageResult.success(userCouponService.myCoupons(userId, status));
    }

    @Override
    public MassageResult<List<UserCouponDTO>> listUsableUserCoupons(Long userId, BigDecimal amount) {
        return MassageResult.success(userCouponService.listUsable(userId, amount));
    }

    @Override
    public MassageResult<Void> useCoupon(CouponUseReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        userCouponService.use(req.getCouponId(), req.getUserId(), req.getOrderId());
        return MassageResult.success(null);
    }

    @Override
    public MassageResult<Void> releaseCoupon(CouponReleaseReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        userCouponService.release(req.getOrderId());
        return MassageResult.success(null);
    }
}
