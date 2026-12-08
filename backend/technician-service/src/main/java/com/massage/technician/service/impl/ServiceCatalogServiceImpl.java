package com.massage.technician.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import com.massage.technician.api.vo.request.ServiceCategorySaveReq;
import com.massage.technician.api.vo.request.ServiceItemSaveReq;
import com.massage.technician.api.vo.response.ServiceCategoryDTO;
import com.massage.technician.api.vo.response.ServiceItemDTO;
import com.massage.technician.entity.ServiceCategory;
import com.massage.technician.entity.ServiceItem;
import com.massage.technician.mapper.ServiceCategoryMapper;
import com.massage.technician.mapper.ServiceItemMapper;
import com.massage.technician.service.ServiceCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 服务目录服务实现：分类/项目 CRUD（管理端配置，下单阶段引用）
 */
@Service
@RequiredArgsConstructor
public class ServiceCatalogServiceImpl implements ServiceCatalogService {

    private final ServiceCategoryMapper categoryMapper;
    private final ServiceItemMapper itemMapper;

    @Override
    public List<ServiceCategoryDTO> listCategories(Integer status) {
        LambdaQueryWrapper<ServiceCategory> wrapper = new LambdaQueryWrapper<>();
        if (status != null) {
            wrapper.eq(ServiceCategory::getStatus, status);
        }
        wrapper.orderByAsc(ServiceCategory::getSort);
        return categoryMapper.selectList(wrapper).stream().map(this::toCategoryDto).collect(Collectors.toList());
    }

    @Override
    public ServiceCategoryDTO createCategory(ServiceCategorySaveReq req) {
        if (req == null || !StringUtils.hasText(req.getName())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "分类名必填");
        }
        ServiceCategory category = new ServiceCategory();
        category.setName(req.getName().trim());
        category.setIcon(req.getIcon());
        category.setSort(req.getSort() == null ? 0 : req.getSort());
        category.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        categoryMapper.insert(category);
        return toCategoryDto(category);
    }

    @Override
    public ServiceCategoryDTO updateCategory(Long id, ServiceCategorySaveReq req) {
        ServiceCategory category = getCategory(id);
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        if (req.getName() != null) {
            if (!StringUtils.hasText(req.getName())) {
                throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "分类名不能为空");
            }
            category.setName(req.getName().trim());
        }
        if (req.getIcon() != null) {
            category.setIcon(req.getIcon());
        }
        if (req.getSort() != null) {
            category.setSort(req.getSort());
        }
        if (req.getStatus() != null) {
            category.setStatus(req.getStatus());
        }
        categoryMapper.updateById(category);
        return toCategoryDto(category);
    }

    @Override
    public List<ServiceItemDTO> listItems(Long categoryId, Integer status) {
        LambdaQueryWrapper<ServiceItem> wrapper = new LambdaQueryWrapper<>();
        if (categoryId != null) {
            wrapper.eq(ServiceItem::getCategoryId, categoryId);
        }
        if (status != null) {
            wrapper.eq(ServiceItem::getStatus, status);
        }
        wrapper.orderByAsc(ServiceItem::getCategoryId, ServiceItem::getId);
        List<ServiceItem> items = itemMapper.selectList(wrapper);

        Map<Long, ServiceCategory> categoryMap = categoryMapper.selectList(null).stream()
                .collect(Collectors.toMap(ServiceCategory::getId, Function.identity(), (a, b) -> a));
        return items.stream()
                .map(item -> {
                    ServiceItemDTO dto = toItemDto(item);
                    ServiceCategory category = categoryMap.get(item.getCategoryId());
                    if (category != null) {
                        dto.setCategoryName(category.getName());
                    }
                    return dto;
                })
                .collect(Collectors.toList());
    }

    @Override
    public ServiceItemDTO createItem(ServiceItemSaveReq req) {
        ServiceItem item = buildItem(null, req);
        itemMapper.insert(item);
        return itemToDtoWithCategory(item);
    }

    @Override
    public ServiceItemDTO updateItem(Long id, ServiceItemSaveReq req) {
        ServiceItem item = getItem(id);
        buildItem(item, req);
        itemMapper.updateById(item);
        return itemToDtoWithCategory(item);
    }

    @Override
    public void updateItemStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "项目状态仅支持：0 下架 / 1 上架");
        }
        ServiceItem item = getItem(id);
        item.setStatus(status);
        itemMapper.updateById(item);
    }

    // ==================== 私有辅助 ====================

    private ServiceItem buildItem(ServiceItem target, ServiceItemSaveReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        if (req.getCategoryId() == null || categoryMapper.selectById(req.getCategoryId()) == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "分类不存在");
        }
        if (!StringUtils.hasText(req.getName())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "项目名必填");
        }
        if (req.getDurationMin() == null || req.getDurationMin() <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "服务时长必须大于 0 分钟");
        }
        if (req.getPrice() == null || req.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "价格不能为负");
        }
        ServiceItem item = target == null ? new ServiceItem() : target;
        item.setCategoryId(req.getCategoryId());
        item.setName(req.getName().trim());
        item.setDurationMin(req.getDurationMin());
        item.setPrice(req.getPrice());
        item.setIntroduce(req.getIntroduce());
        if (target == null) {
            item.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        }
        return item;
    }

    @Override
    public ServiceItemDTO getItemById(Long id) {
        ServiceItem item = getItem(id);
        return itemToDtoWithCategory(item);
    }

    private ServiceCategory getCategory(Long id) {
        ServiceCategory category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "分类不存在");
        }
        return category;
    }

    private ServiceItem getItem(Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        ServiceItem item = itemMapper.selectById(id);
        if (item == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "服务项目不存在");
        }
        return item;
    }

    private ServiceItemDTO itemToDtoWithCategory(ServiceItem item) {
        ServiceItemDTO dto = toItemDto(item);
        ServiceCategory category = categoryMapper.selectById(item.getCategoryId());
        if (category != null) {
            dto.setCategoryName(category.getName());
        }
        return dto;
    }

    private ServiceCategoryDTO toCategoryDto(ServiceCategory c) {
        ServiceCategoryDTO dto = new ServiceCategoryDTO();
        dto.setId(c.getId());
        dto.setName(c.getName());
        dto.setIcon(c.getIcon());
        dto.setSort(c.getSort());
        dto.setStatus(c.getStatus());
        return dto;
    }

    private ServiceItemDTO toItemDto(ServiceItem item) {
        ServiceItemDTO dto = new ServiceItemDTO();
        dto.setId(item.getId());
        dto.setCategoryId(item.getCategoryId());
        dto.setName(item.getName());
        dto.setDurationMin(item.getDurationMin());
        dto.setPrice(item.getPrice());
        dto.setIntroduce(item.getIntroduce());
        dto.setStatus(item.getStatus());
        return dto;
    }
}
