package com.massage.ops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import com.massage.ops.api.dto.BannerDTO;
import com.massage.ops.api.dto.BannerSaveReq;
import com.massage.ops.entity.Banner;
import com.massage.ops.mapper.BannerMapper;
import com.massage.ops.service.BannerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Banner 运营位服务实现
 */
@Service
@RequiredArgsConstructor
public class BannerServiceImpl implements BannerService {

    private static final int STATUS_ON = 1;
    private static final int STATUS_OFF = 0;

    private final BannerMapper bannerMapper;

    @Override
    public List<BannerDTO> listAll() {
        return bannerMapper.selectList(new LambdaQueryWrapper<Banner>()
                        .eq(Banner::getIsDeleted, 0)
                        .orderByAsc(Banner::getSort))
                .stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    public List<BannerDTO> listOnline() {
        return bannerMapper.selectList(new LambdaQueryWrapper<Banner>()
                        .eq(Banner::getIsDeleted, 0)
                        .eq(Banner::getStatus, STATUS_ON)
                        .orderByAsc(Banner::getSort))
                .stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BannerDTO create(BannerSaveReq req) {
        validate(req);
        Banner banner = new Banner();
        apply(req, banner);
        bannerMapper.insert(banner);
        return toDto(banner);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BannerDTO update(Long id, BannerSaveReq req) {
        Banner banner = getEntity(id);
        validate(req);
        apply(req, banner);
        bannerMapper.updateById(banner);
        return toDto(banner);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Banner banner = getEntity(id);
        banner.setIsDeleted(1);
        bannerMapper.updateById(banner);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BannerDTO updateStatus(Long id, Integer status) {
        if (status == null || (status != STATUS_ON && status != STATUS_OFF)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "状态仅支持 1上架/0下架");
        }
        Banner banner = getEntity(id);
        banner.setStatus(status);
        bannerMapper.updateById(banner);
        return toDto(banner);
    }

    private void validate(BannerSaveReq req) {
        if (req == null || !StringUtils.hasText(req.getBannerName()) || !StringUtils.hasText(req.getImageUrl())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "Banner 名称与图片 URL 必填");
        }
        if (req.getLinkType() != null && req.getLinkType() != 1 && req.getLinkType() != 2) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "跳转类型仅支持 1内部页面/2外部链接");
        }
    }

    private void apply(BannerSaveReq req, Banner banner) {
        banner.setBannerName(req.getBannerName());
        banner.setImageUrl(req.getImageUrl());
        banner.setLinkType(req.getLinkType() == null ? 1 : req.getLinkType());
        banner.setLinkUrl(req.getLinkUrl());
        banner.setSort(req.getSort() == null ? 0 : req.getSort());
        banner.setStatus(req.getStatus() == null ? STATUS_ON : req.getStatus());
    }

    private Banner getEntity(Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Banner banner = bannerMapper.selectById(id);
        if (banner == null || banner.getIsDeleted() != null && banner.getIsDeleted() == 1) {
            throw new BusinessException(MassageResultCode.ERROR.getCode(), "Banner 不存在");
        }
        return banner;
    }

    private BannerDTO toDto(Banner banner) {
        BannerDTO dto = new BannerDTO();
        dto.setId(banner.getId());
        dto.setBannerName(banner.getBannerName());
        dto.setImageUrl(banner.getImageUrl());
        dto.setLinkType(banner.getLinkType());
        dto.setLinkUrl(banner.getLinkUrl());
        dto.setSort(banner.getSort());
        dto.setStatus(banner.getStatus());
        dto.setCreateTime(banner.getCreateTime());
        return dto;
    }
}
