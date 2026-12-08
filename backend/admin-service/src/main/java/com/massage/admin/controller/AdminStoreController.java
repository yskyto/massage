package com.massage.admin.controller;

import com.massage.admin.auth.AdminSessionContext;
import com.massage.admin.auth.RequirePerm;
import com.massage.admin.dto.AdminSessionDTO;
import com.massage.admin.service.AdminOrgService;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import com.massage.technician.api.StoreFeignFacade;
import com.massage.technician.api.vo.request.StoreSaveReq;
import com.massage.technician.api.vo.request.TechnicianStatusReq;
import com.massage.technician.api.vo.response.StoreDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端门店管理（数据在 technician-service 领域，本服务聚合 + 鉴权 + 数据权限）。
 * 权限点：store:list 列表 / store:create 新增 / store:update 编辑（含启停）/ store:delete 删除。
 * 数据权限：按角色 data_scope + 账号组织树解析可见城市集合，注入门店列表过滤；创建校验城市命中。
 */
@RestController
@RequestMapping("/admin/stores")
@RequiredArgsConstructor
public class AdminStoreController {

    private static final String PERM_STORE_LIST = "store:list";
    private static final String PERM_STORE_CREATE = "store:create";
    private static final String PERM_STORE_UPDATE = "store:update";
    private static final String PERM_STORE_DELETE = "store:delete";

    private final AdminOrgService adminOrgService;
    private final StoreFeignFacade storeFeignFacade;

    /** 门店列表（可按城市/状态过滤；普通入驻门店按可见城市过滤） */
    @RequirePerm(PERM_STORE_LIST)
    @GetMapping
    public MassageResult<List<StoreDTO>> listStores(@RequestParam(value = "cityCode", required = false) String cityCode,
                                                    @RequestParam(value = "status", required = false) Integer status) {
        AdminSessionDTO session = AdminSessionContext.get();
        List<String> visibleCities = adminOrgService.findVisibleCityCodes(session.getDataScope(), session.getOrgId());
        return storeFeignFacade.listStores(cityCode, status, visibleCities);
    }

    /** 新增门店（cityCode 必须命中数据权限可见城市） */
    @RequirePerm(PERM_STORE_CREATE)
    @PostMapping
    public MassageResult<StoreDTO> createStore(@RequestBody StoreSaveReq req) {
        if (req == null || !StringUtils.hasText(req.getStoreName()) || !StringUtils.hasText(req.getCityCode())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "门店名称、所属城市必填");
        }
        AdminSessionDTO session = AdminSessionContext.get();
        List<String> visibleCities = adminOrgService.findVisibleCityCodes(session.getDataScope(), session.getOrgId());
        if (visibleCities != null && !visibleCities.contains(req.getCityCode().trim())) {
            throw new BusinessException(MassageResultCode.FORBIDDEN.getCode(), "无权在该城市创建门店");
        }
        return storeFeignFacade.createStore(req);
    }

    /** 编辑门店 */
    @RequirePerm(PERM_STORE_UPDATE)
    @PutMapping("/{id}")
    public MassageResult<StoreDTO> updateStore(@PathVariable("id") Long id, @RequestBody StoreSaveReq req) {
        return storeFeignFacade.updateStore(id, req);
    }

    /** 门店启停 */
    @RequirePerm(PERM_STORE_UPDATE)
    @PostMapping("/{id}/status")
    public MassageResult<Void> updateStoreStatus(@PathVariable("id") Long id, @RequestBody TechnicianStatusReq req) {
        return storeFeignFacade.updateStoreStatus(id, req);
    }

    /** 删除门店（已被技师挂靠不可删） */
    @RequirePerm(PERM_STORE_DELETE)
    @DeleteMapping("/{id}")
    public MassageResult<Void> deleteStore(@PathVariable("id") Long id) {
        return storeFeignFacade.deleteStore(id);
    }
}
