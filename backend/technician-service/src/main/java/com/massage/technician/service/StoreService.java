package com.massage.technician.service;

import com.massage.technician.api.vo.request.StoreSaveReq;
import com.massage.technician.api.vo.response.StoreDTO;

import java.util.List;

/**
 * 门店服务：门店 CRUD（管理端门店管理页；技师挂靠复用技师接口）
 */
public interface StoreService {

    /** 门店列表（城市/状态可选过滤；cityCodes 数据权限可见城市集合，命中过滤，按 storeType 升序） */
    List<StoreDTO> listStores(String cityCode, Integer status, List<String> cityCodes);

    /** 门店详情 */
    StoreDTO getById(Long id);

    /** 新增门店 */
    StoreDTO createStore(StoreSaveReq req);

    /** 更新门店 */
    StoreDTO updateStore(Long id, StoreSaveReq req);

    /** 门店启停 */
    void updateStoreStatus(Long id, Integer status);

    /** 删除门店（逻辑删除；已被技师挂靠不允许删除） */
    void deleteStore(Long id);
}
