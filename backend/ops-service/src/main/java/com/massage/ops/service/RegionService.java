package com.massage.ops.service;

import com.massage.ops.api.dto.RegionDTO;

import java.util.List;

/**
 * 省市区县行政区划字典服务
 */
public interface RegionService {

    /**
     * 按上级行政区划代码查询直接子级（parentCode 为空串返回省级列表）
     */
    List<RegionDTO> listChildren(String parentCode);

    /**
     * 按行政区划代码查询单条（不存在返回 null）
     */
    RegionDTO getByCode(String code);

    /**
     * 按层级查询全部（level：1 省 2 市 3 区县），供前端构建编码→名称映射表
     */
    List<RegionDTO> listByLevel(Integer level);
}
