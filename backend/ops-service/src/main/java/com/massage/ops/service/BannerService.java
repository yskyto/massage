package com.massage.ops.service;

import com.massage.ops.api.dto.BannerDTO;
import com.massage.ops.api.dto.BannerSaveReq;

import java.util.List;

/**
 * Banner 运营位服务
 */
public interface BannerService {

    /** 全量列表（含下架，按 sort 升序） */
    List<BannerDTO> listAll();

    /** 上架列表（C 端，仅 status=1，按 sort 升序） */
    List<BannerDTO> listOnline();

    /** 新增 */
    BannerDTO create(BannerSaveReq req);

    /** 更新 */
    BannerDTO update(Long id, BannerSaveReq req);

    /** 删除（软删） */
    void delete(Long id);

    /** 上下架 */
    BannerDTO updateStatus(Long id, Integer status);
}
