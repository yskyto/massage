package com.massage.ops.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.ops.api.dto.RegionDTO;
import com.massage.ops.entity.Region;
import com.massage.ops.mapper.RegionMapper;
import com.massage.ops.service.RegionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 省市区县行政区划字典服务实现
 */
@Service
@RequiredArgsConstructor
public class RegionServiceImpl implements RegionService {

    private final RegionMapper regionMapper;

    @Override
    public List<RegionDTO> listChildren(String parentCode) {
        String p = parentCode == null ? "" : parentCode.trim();
        LambdaQueryWrapper<Region> qw = new LambdaQueryWrapper<Region>()
                .eq(Region::getParentCode, p)
                .eq(Region::getStatus, 1)
                .eq(Region::getIsDeleted, 0)
                .orderByAsc(Region::getSort)
                .orderByAsc(Region::getCode);
        return regionMapper.selectList(qw).stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    public RegionDTO getByCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return null;
        }
        Region r = regionMapper.selectOne(new LambdaQueryWrapper<Region>()
                .eq(Region::getCode, code.trim())
                .eq(Region::getStatus, 1)
                .eq(Region::getIsDeleted, 0)
                .last("LIMIT 1"));
        return r == null ? null : toDto(r);
    }

    @Override
    public List<RegionDTO> listByLevel(Integer level) {
        if (level == null || level < 1 || level > 3) {
            return java.util.Collections.emptyList();
        }
        LambdaQueryWrapper<Region> qw = new LambdaQueryWrapper<Region>()
                .eq(Region::getLevel, level)
                .eq(Region::getStatus, 1)
                .eq(Region::getIsDeleted, 0)
                .orderByAsc(Region::getSort)
                .orderByAsc(Region::getCode);
        return regionMapper.selectList(qw).stream().map(this::toDto).collect(Collectors.toList());
    }

    private RegionDTO toDto(Region r) {
        RegionDTO dto = new RegionDTO();
        dto.setId(r.getId());
        dto.setCode(r.getCode());
        dto.setName(r.getName());
        dto.setLevel(r.getLevel());
        dto.setParentCode(r.getParentCode());
        return dto;
    }
}
