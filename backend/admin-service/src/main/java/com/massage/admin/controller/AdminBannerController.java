package com.massage.admin.controller;

import com.massage.admin.auth.RequirePerm;
import com.massage.common.result.MassageResult;
import com.massage.ops.api.OpsFeignFacade;
import com.massage.ops.api.dto.BannerDTO;
import com.massage.ops.api.dto.BannerSaveReq;
import com.massage.ops.api.dto.StatusSaveReq;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端 Banner 运营位（数据在 ops-service 领域，本服务聚合 + 鉴权）。
 * 权限点：banner:list 列表 / banner:create 新增 / banner:update 编辑 / banner:delete 删除。
 */
@RestController
@RequestMapping("/admin/banners")
@RequiredArgsConstructor
public class AdminBannerController {

    private static final String PERM_BANNER_LIST = "banner:list";
    private static final String PERM_BANNER_CREATE = "banner:create";
    private static final String PERM_BANNER_UPDATE = "banner:update";
    private static final String PERM_BANNER_DELETE = "banner:delete";

    private final OpsFeignFacade opsFeignFacade;

    /** Banner 全量列表（含下架，按 sort 升序） */
    @RequirePerm(PERM_BANNER_LIST)
    @GetMapping
    public MassageResult<List<BannerDTO>> listBanners() {
        return opsFeignFacade.listBanners();
    }

    /** 新增 Banner */
    @RequirePerm(PERM_BANNER_CREATE)
    @PostMapping
    public MassageResult<BannerDTO> createBanner(@RequestBody BannerSaveReq req) {
        return opsFeignFacade.createBanner(req);
    }

    /** 编辑 Banner */
    @RequirePerm(PERM_BANNER_UPDATE)
    @PutMapping("/{id}")
    public MassageResult<BannerDTO> updateBanner(@PathVariable("id") Long id, @RequestBody BannerSaveReq req) {
        return opsFeignFacade.updateBanner(id, req);
    }

    /** 删除 Banner（软删） */
    @RequirePerm(PERM_BANNER_DELETE)
    @DeleteMapping("/{id}")
    public MassageResult<Void> deleteBanner(@PathVariable("id") Long id) {
        return opsFeignFacade.deleteBanner(id);
    }

    /** Banner 上下架 */
    @RequirePerm(PERM_BANNER_UPDATE)
    @PostMapping("/{id}/status")
    public MassageResult<BannerDTO> updateBannerStatus(@PathVariable("id") Long id, @RequestBody StatusSaveReq req) {
        return opsFeignFacade.updateBannerStatus(id, req);
    }
}
