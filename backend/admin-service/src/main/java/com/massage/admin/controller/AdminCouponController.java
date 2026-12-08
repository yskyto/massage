package com.massage.admin.controller;

import com.massage.admin.auth.RequirePerm;
import com.massage.common.result.MassageResult;
import com.massage.ops.api.OpsFeignFacade;
import com.massage.ops.api.dto.CouponPageResult;
import com.massage.ops.api.dto.CouponSaveReq;
import com.massage.ops.api.dto.CouponTemplateDTO;
import com.massage.ops.api.dto.StatusSaveReq;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端优惠券模板（数据在 ops-service 领域，本服务聚合 + 鉴权）。
 * 权限点：coupon:list / coupon:create / coupon:update / coupon:delete。
 */
@RestController
@RequestMapping("/admin/coupons")
@RequiredArgsConstructor
public class AdminCouponController {

    private static final String PERM_COUPON_LIST = "coupon:list";
    private static final String PERM_COUPON_CREATE = "coupon:create";
    private static final String PERM_COUPON_UPDATE = "coupon:update";
    private static final String PERM_COUPON_DELETE = "coupon:delete";

    private final OpsFeignFacade opsFeignFacade;

    /** 券模板分页（status 空查全部） */
    @RequirePerm(PERM_COUPON_LIST)
    @GetMapping
    public MassageResult<CouponPageResult> page(@RequestParam(value = "status", required = false) Integer status,
                                                @RequestParam(value = "page", defaultValue = "1") Integer page,
                                                @RequestParam(value = "size", defaultValue = "10") Integer size) {
        return opsFeignFacade.pageCouponTemplates(status, page, size);
    }

    /** 新增券模板 */
    @RequirePerm(PERM_COUPON_CREATE)
    @PostMapping
    public MassageResult<CouponTemplateDTO> create(@RequestBody CouponSaveReq req) {
        return opsFeignFacade.createCouponTemplate(req);
    }

    /** 编辑券模板 */
    @RequirePerm(PERM_COUPON_UPDATE)
    @PutMapping("/{id}")
    public MassageResult<CouponTemplateDTO> update(@PathVariable("id") Long id, @RequestBody CouponSaveReq req) {
        return opsFeignFacade.updateCouponTemplate(id, req);
    }

    /** 删除券模板（软删） */
    @RequirePerm(PERM_COUPON_DELETE)
    @DeleteMapping("/{id}")
    public MassageResult<Void> delete(@PathVariable("id") Long id) {
        return opsFeignFacade.deleteCouponTemplate(id);
    }

    /** 启停（1 启用 / 0 停用） */
    @RequirePerm(PERM_COUPON_UPDATE)
    @PostMapping("/{id}/status")
    public MassageResult<CouponTemplateDTO> updateStatus(@PathVariable("id") Long id, @RequestBody StatusSaveReq req) {
        return opsFeignFacade.updateCouponTemplateStatus(id, req);
    }
}
