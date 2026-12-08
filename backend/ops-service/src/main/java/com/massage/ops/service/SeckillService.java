package com.massage.ops.service;

import com.massage.ops.api.dto.SeckillItemDTO;
import com.massage.ops.api.dto.SeckillSaveReq;

import java.util.List;

/**
 * 秒杀配置服务
 */
public interface SeckillService {

    /** 全量列表（管理端，含下架） */
    List<SeckillItemDTO> listAll();

    /** 上架且未过期列表（C 端首页） */
    List<SeckillItemDTO> listOnline();

    SeckillItemDTO create(SeckillSaveReq req);

    SeckillItemDTO update(Long id, SeckillSaveReq req);

    void delete(Long id);

    SeckillItemDTO updateStatus(Long id, Integer status);
}
