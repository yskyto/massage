package com.massage.technician.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResultCode;
import com.massage.technician.api.vo.request.StoreSaveReq;
import com.massage.technician.api.vo.response.StoreDTO;
import com.massage.technician.entity.Store;
import com.massage.technician.entity.Technician;
import com.massage.technician.mapper.StoreMapper;
import com.massage.technician.mapper.TechnicianMapper;
import com.massage.technician.service.StoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 门店服务实现：门店 CRUD（管理端门店管理页）。
 * 平台只做技术服务：门店均为普通入驻门店（store_type=0），无"平台总店/平台直营店"概念。
 */
@Service
@RequiredArgsConstructor
public class StoreServiceImpl implements StoreService {

    private final StoreMapper storeMapper;
    private final TechnicianMapper technicianMapper;

    @Override
    public List<StoreDTO> listStores(String cityCode, Integer status, List<String> cityCodes) {
        LambdaQueryWrapper<Store> wrapper = new LambdaQueryWrapper<>();
        // 仅普通入驻门店；历史保留 store_type=1 的种子记录不对外展示
        wrapper.eq(Store::getStoreType, 0);
        if (StringUtils.hasText(cityCode)) {
            wrapper.eq(Store::getCityCode, cityCode.trim());
        }
        if (status != null) {
            wrapper.eq(Store::getStatus, status);
        }
        if (cityCodes != null && !cityCodes.isEmpty()) {
            // 数据权限：按可见城市过滤（无平台总店特殊可见性）
            wrapper.in(Store::getCityCode, cityCodes);
        }
        wrapper.orderByDesc(Store::getId);
        return storeMapper.selectList(wrapper).stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    public StoreDTO getById(Long id) {
        return toDto(getStore(id));
    }

    @Override
    public StoreDTO createStore(StoreSaveReq req) {
        Store store = buildStore(null, req);
        storeMapper.insert(store);
        return toDto(store);
    }

    @Override
    public StoreDTO updateStore(Long id, StoreSaveReq req) {
        Store store = getStore(id);
        buildStore(store, req);
        storeMapper.updateById(store);
        return toDto(store);
    }

    @Override
    public void updateStoreStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "门店状态仅支持：0 停用 / 1 启用");
        }
        Store store = getStore(id);
        store.setStatus(status);
        storeMapper.updateById(store);
    }

    @Override
    public void deleteStore(Long id) {
        Store store = getStore(id);
        // 已被技师挂靠的门店不允许删除（提示先转移技师或停用）
        Long bound = technicianMapper.selectCount(new LambdaQueryWrapper<Technician>()
                .eq(Technician::getStoreId, id));
        if (bound != null && bound > 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(),
                    "该门店下还有 " + bound + " 名技师，请先转移技师或停用门店");
        }
        storeMapper.deleteById(id);
    }

    // ==================== 私有辅助 ====================

    private Store getStore(Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        Store store = storeMapper.selectById(id);
        if (store == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "门店不存在");
        }
        // 历史 store_type=1 种子记录（原"平台总店"）对外视为不存在，编辑/停用/删除均不可达
        if (store.getStoreType() != null && store.getStoreType() == 1) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "门店不存在");
        }
        return store;
    }

    private Store buildStore(Store target, StoreSaveReq req) {
        if (req == null) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        if (!StringUtils.hasText(req.getStoreName())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "门店名称必填");
        }
        if (!StringUtils.hasText(req.getCityCode())) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "所属城市必填");
        }
        if (req.getStoreType() != null && req.getStoreType() != 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST.getCode(), "门店类型仅支持普通门店");
        }
        Store store = target == null ? new Store() : target;
        store.setStoreName(req.getStoreName().trim());
        store.setStoreType(0);
        store.setCityCode(req.getCityCode().trim());
        store.setOrgId(req.getOrgId());
        store.setAddress(req.getAddress());
        store.setContactName(req.getContactName());
        store.setContactPhone(req.getContactPhone());
        if (target == null) {
            store.setStatus(req.getStatus() == null ? 1 : req.getStatus());
        }
        return store;
    }

    private StoreDTO toDto(Store store) {
        StoreDTO dto = new StoreDTO();
        dto.setId(store.getId());
        dto.setStoreName(store.getStoreName());
        dto.setStoreType(store.getStoreType() == null ? 0 : store.getStoreType());
        dto.setCityCode(store.getCityCode());
        dto.setRating(store.getRating());
        dto.setOrderCount(store.getOrderCount());
        dto.setTechnicianCount(countTechnicians(store.getId()));
        dto.setOrgId(store.getOrgId());
        dto.setAddress(store.getAddress());
        dto.setContactName(store.getContactName());
        dto.setContactPhone(store.getContactPhone());
        dto.setStatus(store.getStatus());
        dto.setCreateTime(store.getCreateTime());
        return dto;
    }

    /** 门店认证技师数：挂靠技师中 status=1（正常接单）的数量 */
    private Integer countTechnicians(Long storeId) {
        Long count = technicianMapper.selectCount(new LambdaQueryWrapper<Technician>()
                .eq(Technician::getStoreId, storeId)
                .eq(Technician::getStatus, 1)
                .eq(Technician::getIsDeleted, 0));
        return count == null ? 0 : count.intValue();
    }
}
