package com.massage.ops.service;

import com.massage.ops.api.dto.CouponPageResult;
import com.massage.ops.api.dto.CouponSaveReq;
import com.massage.ops.api.dto.CouponTemplateDTO;

import java.util.List;

/**
 * 优惠券模板服务：管理端 CRUD + C 端领券中心可领列表
 */
public interface CouponService {

    /** 分页（管理端；status 为空查全部） */
    CouponPageResult page(Integer status, Integer page, Integer size);

    /** 领券中心可领列表（启用 + 有效期内 + 未领完） */
    List<CouponTemplateDTO> listClaimable();

    CouponTemplateDTO create(CouponSaveReq req);

    CouponTemplateDTO update(Long id, CouponSaveReq req);

    void delete(Long id);

    CouponTemplateDTO updateStatus(Long id, Integer status);

    /** 已领取数量 */
    long claimedCount(Long templateId);
}
