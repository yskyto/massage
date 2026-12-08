package com.massage.technician.service;

import com.massage.technician.api.vo.request.ServiceCategorySaveReq;
import com.massage.technician.api.vo.request.ServiceItemSaveReq;
import com.massage.technician.api.vo.response.ServiceCategoryDTO;
import com.massage.technician.api.vo.response.ServiceItemDTO;

import java.util.List;

/**
 * 服务目录服务：分类与项目 CRUD（管理端配置，C 端/下单阶段引用）
 */
public interface ServiceCatalogService {

    /** 分类列表（status 可选过滤，按 sort 排序） */
    List<ServiceCategoryDTO> listCategories(Integer status);

    /** 新增分类 */
    ServiceCategoryDTO createCategory(ServiceCategorySaveReq req);

    /** 更新分类 */
    ServiceCategoryDTO updateCategory(Long id, ServiceCategorySaveReq req);

    /** 项目列表（分类/状态可选过滤，附分类名） */
    List<ServiceItemDTO> listItems(Long categoryId, Integer status);

    /** 按 ID 查询项目（附分类名；不存在抛 400） */
    ServiceItemDTO getItemById(Long id);

    /** 新增项目 */
    ServiceItemDTO createItem(ServiceItemSaveReq req);

    /** 更新项目 */
    ServiceItemDTO updateItem(Long id, ServiceItemSaveReq req);

    /** 项目上下架 */
    void updateItemStatus(Long id, Integer status);
}
