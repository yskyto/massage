package com.massage.ops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import com.massage.ops.api.dto.SeckillItemDTO;
import com.massage.ops.api.dto.SeckillSaveReq;
import com.massage.ops.entity.SeckillItem;
import com.massage.ops.mapper.SeckillItemMapper;
import com.massage.ops.service.SeckillService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 秒杀配置服务实现：首页"限时特惠"配置项 CRUD（管理端营销配置）
 */
@Service
@RequiredArgsConstructor
public class SeckillServiceImpl implements SeckillService {

    private static final int STATUS_ON = 1;
    private static final int STATUS_OFF = 0;

    private final SeckillItemMapper seckillItemMapper;

    @Override
    public List<SeckillItemDTO> listAll() {
        return seckillItemMapper.selectList(new LambdaQueryWrapper<SeckillItem>()
                        .eq(SeckillItem::getIsDeleted, 0)
                        .orderByAsc(SeckillItem::getSort))
                .stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    public List<SeckillItemDTO> listOnline() {
        return seckillItemMapper.selectList(new LambdaQueryWrapper<SeckillItem>()
                        .eq(SeckillItem::getIsDeleted, 0)
                        .eq(SeckillItem::getStatus, STATUS_ON)
                        .and(w -> w.isNull(SeckillItem::getEndTime).or().gt(SeckillItem::getEndTime, LocalDateTime.now()))
                        .orderByAsc(SeckillItem::getSort))
                .stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SeckillItemDTO create(SeckillSaveReq req) {
        validate(req);
        SeckillItem item = new SeckillItem();
        apply(req, item);
        seckillItemMapper.insert(item);
        return toDto(item);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SeckillItemDTO update(Long id, SeckillSaveReq req) {
        SeckillItem item = getEntity(id);
        validate(req);
        apply(req, item);
        seckillItemMapper.updateById(item);
        return toDto(item);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SeckillItem item = getEntity(id);
        item.setIsDeleted(1);
        seckillItemMapper.updateById(item);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SeckillItemDTO updateStatus(Long id, Integer status) {
        if (status == null || (status != STATUS_ON && status != STATUS_OFF)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "状态仅支持 1上架/0下架");
        }
        SeckillItem item = getEntity(id);
        item.setStatus(status);
        seckillItemMapper.updateById(item);
        return toDto(item);
    }

    private void validate(SeckillSaveReq req) {
        if (req == null || req.getItemId() == null || req.getItemId() <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "关联服务项目必填");
        }
        if (req.getSalePrice() == null || req.getSalePrice().signum() <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "秒杀价必填且大于 0");
        }
        if (!StringUtils.hasText(req.getItemName())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "项目名称必填");
        }
    }

    private void apply(SeckillSaveReq req, SeckillItem item) {
        item.setItemId(req.getItemId());
        item.setItemName(req.getItemName());
        item.setCategoryId(req.getCategoryId());
        item.setCategoryName(req.getCategoryName());
        item.setOriginalPrice(req.getOriginalPrice());
        item.setSalePrice(req.getSalePrice());
        item.setTagText(StringUtils.hasText(req.getTagText()) ? req.getTagText() : "限时秒杀");
        item.setDurationMin(req.getDurationMin());
        item.setImageUrl(req.getImageUrl());
        item.setEndTime(req.getEndTime());
        item.setSort(req.getSort() == null ? 0 : req.getSort());
        item.setStatus(req.getStatus() == null ? STATUS_ON : req.getStatus());
    }

    private SeckillItem getEntity(Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        SeckillItem item = seckillItemMapper.selectById(id);
        if (item == null || item.getIsDeleted() != null && item.getIsDeleted() == 1) {
            throw new BusinessException(MassageResultCode.ERROR.getCode(), "秒杀配置不存在");
        }
        return item;
    }

    private SeckillItemDTO toDto(SeckillItem item) {
        SeckillItemDTO dto = new SeckillItemDTO();
        dto.setId(item.getId());
        dto.setItemId(item.getItemId());
        dto.setItemName(item.getItemName());
        dto.setCategoryId(item.getCategoryId());
        dto.setCategoryName(item.getCategoryName());
        dto.setOriginalPrice(item.getOriginalPrice());
        dto.setSalePrice(item.getSalePrice());
        dto.setTagText(item.getTagText());
        dto.setDurationMin(item.getDurationMin());
        dto.setImageUrl(item.getImageUrl());
        dto.setEndTime(item.getEndTime());
        dto.setSort(item.getSort());
        dto.setStatus(item.getStatus());
        dto.setCreateTime(item.getCreateTime());
        return dto;
    }
}
