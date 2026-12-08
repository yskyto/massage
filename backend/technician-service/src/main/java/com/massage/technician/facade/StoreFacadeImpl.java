package com.massage.technician.facade;

import com.massage.common.result.MassageResult;
import com.massage.technician.api.StoreFeignFacade;
import com.massage.technician.api.vo.request.StoreSaveReq;
import com.massage.technician.api.vo.request.TechnicianStatusReq;
import com.massage.technician.api.vo.response.StoreDTO;
import com.massage.technician.service.StoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 门店契约实现：implements StoreFeignFacade，Spring MVC 注册与接口注解同一映射（内部路径，网关剥两级）
 */
@RestController
@RequiredArgsConstructor
public class StoreFacadeImpl implements StoreFeignFacade {

    private final StoreService storeService;

    @Override
    public MassageResult<List<StoreDTO>> listStores(String cityCode, Integer status, List<String> cityCodes) {
        return MassageResult.success(storeService.listStores(cityCode, status, cityCodes));
    }

    @Override
    public MassageResult<StoreDTO> getById(Long id) {
        return MassageResult.success(storeService.getById(id));
    }

    @Override
    public MassageResult<StoreDTO> createStore(StoreSaveReq req) {
        return MassageResult.success(storeService.createStore(req));
    }

    @Override
    public MassageResult<StoreDTO> updateStore(Long id, StoreSaveReq req) {
        return MassageResult.success(storeService.updateStore(id, req));
    }

    @Override
    public MassageResult<Void> updateStoreStatus(Long id, TechnicianStatusReq req) {
        Integer status = req == null ? null : req.getStatus();
        storeService.updateStoreStatus(id, status);
        return MassageResult.success(null);
    }

    @Override
    public MassageResult<Void> deleteStore(Long id) {
        storeService.deleteStore(id);
        return MassageResult.success(null);
    }
}
