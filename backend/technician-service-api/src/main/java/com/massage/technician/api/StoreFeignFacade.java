package com.massage.technician.api;

import com.massage.common.result.MassageResult;
import com.massage.technician.api.vo.request.StoreSaveReq;
import com.massage.technician.api.vo.request.TechnicianStatusReq;
import com.massage.technician.api.vo.response.StoreDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 门店服务 RPC 契约门面：服务间调用（Feign 代理）与实现方（StoreFacadeImpl）共用本接口。
 * 路径与签名唯一来源于本接口注解；实现方 implements 本接口即被 Spring MVC 注册同一映射，
 * 类上无需再写 @RequestMapping。内部路径不含 /api（网关 /api/{service}/** StripPrefix=2 剥两级）。
 * <p>领域边界：门店是技师的组织归属（技师可挂靠门店，store_id 可空 = 平台直管）。
 * 面向聚合服务：admin-service（管理端门店管理页）经 Feign 调用；技师挂靠复用技师接口。
 */
@FeignClient(name = "technician-service", contextId = "storeServiceClient")
public interface StoreFeignFacade {

    /** 门店列表（城市/状态可选过滤；cityCodes 数据权限可见城市集合，命中过滤；逻辑删除排除） */
    @GetMapping("/store/list")
    MassageResult<List<StoreDTO>> listStores(@RequestParam(value = "cityCode", required = false) String cityCode,
                                             @RequestParam(value = "status", required = false) Integer status,
                                             @RequestParam(value = "cityCodes", required = false) List<String> cityCodes);

    /** 门店详情 */
    @GetMapping("/store/{id}")
    MassageResult<StoreDTO> getById(@PathVariable("id") Long id);

    /** 新增门店 */
    @PostMapping("/store/create")
    MassageResult<StoreDTO> createStore(@RequestBody StoreSaveReq req);

    /** 更新门店 */
    @PutMapping("/store/{id}")
    MassageResult<StoreDTO> updateStore(@PathVariable("id") Long id, @RequestBody StoreSaveReq req);

    /** 门店启停 */
    @PostMapping("/store/{id}/status")
    MassageResult<Void> updateStoreStatus(@PathVariable("id") Long id, @RequestBody TechnicianStatusReq req);

    /** 删除门店（逻辑删除；已被技师挂靠的门店不允许删除） */
    @DeleteMapping("/store/{id}")
    MassageResult<Void> deleteStore(@PathVariable("id") Long id);
}
