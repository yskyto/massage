package com.massage.ops.api;

import com.massage.common.result.MassageResult;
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
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.util.List;

/**
 * 运营服务 RPC 契约门面：服务间调用（Feign 代理）与实现方（OpsFacadeImpl）共用本接口。
 * 路径与签名唯一来源于本接口注解；实现方 implements 本接口即被 Spring MVC 注册同一映射，
 * 类上无需再写 @RequestMapping。
 */
@FeignClient(name = "ops-service", contextId = "opsServiceClient")
public interface OpsFeignFacade {

    /** 按 ID 查询优惠券（内部路径不含 /api：网关 /api/{service}/** StripPrefix=2 剥掉 /api 与服务名两级） */
    @GetMapping("/ops/coupon/{id}")
    MassageResult<CouponDTO> getCouponById(@PathVariable("id") Long id);

    // ==================== 首页 Banner 运营位 ====================

    /** Banner 全量列表（管理端，含下架，按 sort 升序） */
    @GetMapping("/ops/banners")
    MassageResult<List<BannerDTO>> listBanners();

    /** Banner 上架列表（C 端首页，仅 status=1，按 sort 升序） */
    @GetMapping("/ops/banners/online")
    MassageResult<List<BannerDTO>> listOnlineBanners();

    /** 新增 Banner */
    @PostMapping("/ops/banners")
    MassageResult<BannerDTO> createBanner(@RequestBody BannerSaveReq req);

    /** 更新 Banner */
    @PutMapping("/ops/banners/{id}")
    MassageResult<BannerDTO> updateBanner(@PathVariable("id") Long id, @RequestBody BannerSaveReq req);

    /** 删除 Banner（软删） */
    @DeleteMapping("/ops/banners/{id}")
    MassageResult<Void> deleteBanner(@PathVariable("id") Long id);

    /** Banner 上下架（status: 1 上架 / 0 下架） */
    @PostMapping("/ops/banners/{id}/status")
    MassageResult<BannerDTO> updateBannerStatus(@PathVariable("id") Long id, @RequestBody StatusSaveReq req);

    // ==================== 省市区县行政区划字典 ====================

    /**
     * 按上级行政区划代码查询直接子级（parentCode 为空串返回省级列表）。
     * 三级级联：省（parentCode=""）→ 市（parentCode=省code）→ 区县（parentCode=市code）。
     */
    @GetMapping("/ops/regions/children")
    MassageResult<List<RegionDTO>> listRegionChildren(@RequestParam("parentCode") String parentCode);

    /** 按行政区划代码查询单条（管理端回显用） */
    @GetMapping("/ops/regions/{code}")
    MassageResult<RegionDTO> getRegionByCode(@PathVariable("code") String code);

    /** 按层级查询全部（1 省 / 2 市 / 3 区县），供前端构建编码→名称映射 */
    @GetMapping("/ops/regions/level/{level}")
    MassageResult<List<RegionDTO>> listRegionsByLevel(@PathVariable("level") Integer level);

    // ==================== 限时秒杀配置（首页"限时特惠"） ====================

    /** 秒杀配置全量列表（管理端，含下架，按 sort 升序） */
    @GetMapping("/ops/seckills")
    MassageResult<List<SeckillItemDTO>> listSeckills();

    /** 秒杀上架列表（C 端首页，仅 status=1 且未过期，按 sort 升序） */
    @GetMapping("/ops/seckills/online")
    MassageResult<List<SeckillItemDTO>> listOnlineSeckills();

    /** 新增秒杀配置 */
    @PostMapping("/ops/seckills")
    MassageResult<SeckillItemDTO> createSeckill(@RequestBody SeckillSaveReq req);

    /** 更新秒杀配置 */
    @PutMapping("/ops/seckills/{id}")
    MassageResult<SeckillItemDTO> updateSeckill(@PathVariable("id") Long id, @RequestBody SeckillSaveReq req);

    /** 删除秒杀配置（软删） */
    @DeleteMapping("/ops/seckills/{id}")
    MassageResult<Void> deleteSeckill(@PathVariable("id") Long id);

    /** 秒杀上下架（status: 1 上架 / 0 下架） */
    @PostMapping("/ops/seckills/{id}/status")
    MassageResult<SeckillItemDTO> updateSeckillStatus(@PathVariable("id") Long id, @RequestBody StatusSaveReq req);

    // ==================== 优惠券（E1：模板 + 用户券，下单联动在 trade） ====================

    /** 券模板分页（管理端；status 为空查全部） */
    @GetMapping("/ops/coupons")
    MassageResult<CouponPageResult> pageCouponTemplates(@RequestParam(value = "status", required = false) Integer status,
                                                        @RequestParam(value = "page", required = false) Integer page,
                                                        @RequestParam(value = "size", required = false) Integer size);

    /** 领券中心可领列表（C 端） */
    @GetMapping("/ops/coupons/claimable")
    MassageResult<List<CouponTemplateDTO>> listClaimableCoupons();

    /** 新增券模板（管理端） */
    @PostMapping("/ops/coupons")
    MassageResult<CouponTemplateDTO> createCouponTemplate(@RequestBody CouponSaveReq req);

    /** 更新券模板（管理端） */
    @PutMapping("/ops/coupons/{id}")
    MassageResult<CouponTemplateDTO> updateCouponTemplate(@PathVariable("id") Long id, @RequestBody CouponSaveReq req);

    /** 删除券模板（软删） */
    @DeleteMapping("/ops/coupons/{id}")
    MassageResult<Void> deleteCouponTemplate(@PathVariable("id") Long id);

    /** 券模板启停（1 启用 / 0 停用） */
    @PostMapping("/ops/coupons/{id}/status")
    MassageResult<CouponTemplateDTO> updateCouponTemplateStatus(@PathVariable("id") Long id, @RequestBody StatusSaveReq req);

    /** 领取优惠券（userId 由 BFF 登录态注入） */
    @PostMapping("/ops/coupons/{id}/claim")
    MassageResult<UserCouponDTO> claimCoupon(@PathVariable("id") Long id, @RequestBody CouponClaimReq req);

    /** 我的券（status 为空查全部；含懒过期） */
    @GetMapping("/ops/user-coupons")
    MassageResult<List<UserCouponDTO>> listUserCoupons(@RequestParam("userId") Long userId,
                                                       @RequestParam(value = "status", required = false) Integer status);

    /** 下单选券（未用 + 未过期 + 门槛 ≤ 金额） */
    @GetMapping("/ops/user-coupons/usable")
    MassageResult<List<UserCouponDTO>> listUsableUserCoupons(@RequestParam("userId") Long userId,
                                                             @RequestParam("amount") BigDecimal amount);

    /** 下单占用（trade 调用；幂等） */
    @PostMapping("/ops/user-coupons/use")
    MassageResult<Void> useCoupon(@RequestBody CouponUseReq req);

    /** 取消/退款归还（trade 调用；幂等，按 used_order_id 找回） */
    @PostMapping("/ops/user-coupons/release")
    MassageResult<Void> releaseCoupon(@RequestBody CouponReleaseReq req);
}
