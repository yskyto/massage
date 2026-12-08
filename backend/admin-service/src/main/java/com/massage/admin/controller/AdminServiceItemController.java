package com.massage.admin.controller;

import com.massage.admin.auth.RequirePerm;
import com.massage.common.result.MassageResult;
import com.massage.technician.api.TechnicianFeignFacade;
import com.massage.technician.api.vo.request.ServiceCategorySaveReq;
import com.massage.technician.api.vo.request.ServiceItemSaveReq;
import com.massage.technician.api.vo.request.TechnicianStatusReq;
import com.massage.technician.api.vo.response.ServiceCategoryDTO;
import com.massage.technician.api.vo.response.ServiceItemDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端服务分类 / 服务项目配置（数据在 technician-service 领域，本服务聚合 + 鉴权）。
 * 权限点：service:category:* 分类管理 / service:item:* 项目管理（含上下架）。
 */
@RestController
@RequestMapping("/admin/service")
@RequiredArgsConstructor
public class AdminServiceItemController {

    private static final String PERM_CATEGORY_LIST = "service:category:list";
    private static final String PERM_CATEGORY_CREATE = "service:category:create";
    private static final String PERM_CATEGORY_UPDATE = "service:category:update";
    private static final String PERM_ITEM_LIST = "service:item:list";
    private static final String PERM_ITEM_CREATE = "service:item:create";
    private static final String PERM_ITEM_UPDATE = "service:item:update";
    private static final String PERM_ITEM_STATUS = "service:item:status";

    private final TechnicianFeignFacade technicianFeignFacade;

    // ==================== 服务分类 ====================

    /** 服务分类列表（status 可选过滤） */
    @RequirePerm(PERM_CATEGORY_LIST)
    @GetMapping("/categories")
    public MassageResult<List<ServiceCategoryDTO>> listCategories(
            @RequestParam(value = "status", required = false) Integer status) {
        return technicianFeignFacade.listCategories(status);
    }

    /** 新增服务分类 */
    @RequirePerm(PERM_CATEGORY_CREATE)
    @PostMapping("/categories")
    public MassageResult<ServiceCategoryDTO> createCategory(@RequestBody ServiceCategorySaveReq req) {
        return technicianFeignFacade.createCategory(req);
    }

    /** 编辑服务分类 */
    @RequirePerm(PERM_CATEGORY_UPDATE)
    @PutMapping("/categories/{id}")
    public MassageResult<ServiceCategoryDTO> updateCategory(@PathVariable("id") Long id,
                                                            @RequestBody ServiceCategorySaveReq req) {
        return technicianFeignFacade.updateCategory(id, req);
    }

    // ==================== 服务项目 ====================

    /** 服务项目列表（可按分类/状态过滤） */
    @RequirePerm(PERM_ITEM_LIST)
    @GetMapping("/items")
    public MassageResult<List<ServiceItemDTO>> listItems(
            @RequestParam(value = "categoryId", required = false) Long categoryId,
            @RequestParam(value = "status", required = false) Integer status) {
        return technicianFeignFacade.listItems(categoryId, status);
    }

    /** 新增服务项目 */
    @RequirePerm(PERM_ITEM_CREATE)
    @PostMapping("/items")
    public MassageResult<ServiceItemDTO> createItem(@RequestBody ServiceItemSaveReq req) {
        return technicianFeignFacade.createItem(req);
    }

    /** 编辑服务项目 */
    @RequirePerm(PERM_ITEM_UPDATE)
    @PutMapping("/items/{id}")
    public MassageResult<ServiceItemDTO> updateItem(@PathVariable("id") Long id, @RequestBody ServiceItemSaveReq req) {
        return technicianFeignFacade.updateItem(id, req);
    }

    /** 服务项目上下架 */
    @RequirePerm(PERM_ITEM_STATUS)
    @PostMapping("/items/{id}/status")
    public MassageResult<Void> updateItemStatus(@PathVariable("id") Long id, @RequestBody TechnicianStatusReq req) {
        return technicianFeignFacade.updateItemStatus(id, req);
    }
}
