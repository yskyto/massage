package com.massage.client.controller;

import com.massage.common.exception.BusinessException;
import com.massage.common.result.MassageResult;
import com.massage.common.result.MassageResultCode;
import com.massage.ops.api.OpsFeignFacade;
import com.massage.ops.api.dto.BannerDTO;
import com.massage.ops.api.dto.SeckillItemDTO;
import com.massage.technician.api.StoreFeignFacade;
import com.massage.technician.api.TechnicianFeignFacade;
import com.massage.technician.api.vo.request.TechnicianPageReq;
import com.massage.technician.api.vo.response.ServiceCategoryDTO;
import com.massage.technician.api.vo.response.ServiceItemDTO;
import com.massage.technician.api.vo.response.StoreDTO;
import com.massage.technician.api.vo.response.TechnicianDTO;
import com.massage.technician.api.vo.response.TechnicianPageResult;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * C 端浏览聚合接口（无需登录）：首页聚合 / 技师列表 / 技师详情 / 已开通城市。
 * 网关 /api/client-service/** 前缀走用户公钥验签，白名单之外的 C 端接口按网关规则处理。
 */
@RestController
@RequestMapping("/client")
@RequiredArgsConstructor
public class ClientBrowseController {

    private final TechnicianFeignFacade technicianFeignFacade;
    private final StoreFeignFacade storeFeignFacade;
    private final OpsFeignFacade opsFeignFacade;

    /** 首页聚合：Banner + 秒杀 + 推荐技师 + 极速达 + 优选门店（一次调用） */
    @GetMapping("/home")
    public MassageResult<HomeVO> home(@RequestParam(value = "cityCode", required = false) String cityCode) {
        HomeVO vo = new HomeVO();
        vo.setBanners(opsFeignFacade.listOnlineBanners().getData());
        vo.setSeckills(opsFeignFacade.listOnlineSeckills().getData());
        vo.setCategories(technicianFeignFacade.listCategories(1).getData());
        vo.setHotItems(technicianFeignFacade.listItems(null, 1).getData());

        vo.setRecommended(pageTechnicians(cityCode, "recommend", 10));
        vo.setExpress(pageTechnicians(cityCode, "recommend", 4));
        vo.setStores(listPreferredStores(cityCode));
        return MassageResult.success(vo);
    }

    /** 推荐/极速达技师分页（仅上架且在线） */
    private List<TechnicianDTO> pageTechnicians(String cityCode, String sort, int size) {
        TechnicianPageReq req = new TechnicianPageReq();
        req.setPage(1);
        req.setSize(size);
        req.setStatus(1);
        req.setOnlineStatus(1);
        req.setCityCode(cityCode);
        req.setSort(sort);
        TechnicianPageResult pageResult = technicianFeignFacade.page(req).getData();
        return pageResult == null ? null : pageResult.getRecords();
    }

    /** 优选门店：普通入驻门店（store_type=0）且启用，按评分/单量排序 */
    private List<StoreDTO> listPreferredStores(String cityCode) {
        List<StoreDTO> stores = storeFeignFacade.listStores(cityCode, 1, null).getData();
        if (stores == null) {
            return null;
        }
        return stores.stream()
                .filter(s -> s.getStoreType() == null || s.getStoreType() == 0)
                .sorted((a, b) -> {
                    int byRating = Integer.compare(
                            b.getRating() == null ? 0 : b.getRating().intValue(),
                            a.getRating() == null ? 0 : a.getRating().intValue());
                    return byRating != 0 ? byRating : Integer.compare(
                            b.getOrderCount() == null ? 0 : b.getOrderCount(),
                            a.getOrderCount() == null ? 0 : a.getOrderCount());
                })
                .collect(Collectors.toList());
    }

    /** C 端技师列表（仅上架技师；支持城市/技能标签/排序/分页） */
    @GetMapping("/technicians")
    public MassageResult<TechnicianPageResult> technicians(
            @RequestParam(value = "cityCode", required = false) String cityCode,
            @RequestParam(value = "skillTag", required = false) String skillTag,
            @RequestParam(value = "sort", required = false) String sort,
            @RequestParam(value = "page", required = false) Integer page,
            @RequestParam(value = "size", required = false) Integer size) {
        TechnicianPageReq req = new TechnicianPageReq();
        req.setPage(page == null ? 1 : page);
        req.setSize(size == null ? 20 : size);
        req.setStatus(1);
        req.setOnlineStatus(1);
        req.setCityCode(cityCode);
        req.setSkillTag(skillTag);
        req.setSort(StringUtils.hasText(sort) ? sort : "recommend");
        return technicianFeignFacade.page(req);
    }

    /** 技师详情（含资质/相册/可约时段） */
    @GetMapping("/technicians/{id}")
    public MassageResult<TechnicianDTO> technicianDetail(@PathVariable("id") Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(MassageResultCode.BAD_REQUEST);
        }
        TechnicianDTO dto = technicianFeignFacade.getById(id).getData();
        if (dto == null || dto.getStatus() == null || dto.getStatus() != 1) {
            throw new BusinessException(MassageResultCode.ERROR.getCode(), "技师不存在或未上线");
        }
        // 已下线技师仍可浏览详情（介绍/相册/评价），是否可预约由前端按 onlineStatus 控制
        return MassageResult.success(dto);
    }

    /** 已开通城市（有正常接单技师的城市去重；V2 统一到 ops 运营配置） */
    @GetMapping("/cities")
    public MassageResult<List<CityVO>> cities() {
        List<String> codes = technicianFeignFacade.listCityCodes().getData();
        List<CityVO> result = (codes == null ? List.<String>of() : codes).stream()
                .filter(c -> CITY_NAMES.containsKey(c))
                .map(c -> new CityVO(c, CITY_NAMES.get(c)))
                .collect(Collectors.toList());
        return MassageResult.success(result);
    }

    /** 常用城市字典（code → name；V2 迁 ops 运营配置表维护） */
    private static final Map<String, String> CITY_NAMES = new LinkedHashMap<>();
    static {
        CITY_NAMES.put("411300", "南阳市");
        CITY_NAMES.put("410100", "郑州市");
        CITY_NAMES.put("410300", "洛阳市");
        CITY_NAMES.put("410700", "新乡市");
        CITY_NAMES.put("310000", "上海市");
        CITY_NAMES.put("110000", "北京市");
        CITY_NAMES.put("440100", "广州市");
        CITY_NAMES.put("440300", "深圳市");
        CITY_NAMES.put("330100", "杭州市");
        CITY_NAMES.put("320100", "南京市");
        CITY_NAMES.put("420100", "武汉市");
        CITY_NAMES.put("610100", "西安市");
        CITY_NAMES.put("510100", "成都市");
        CITY_NAMES.put("500000", "重庆市");
    }

    @Data
    public static class HomeVO implements Serializable {
        private List<BannerDTO> banners;
        private List<SeckillItemDTO> seckills;
        private List<ServiceCategoryDTO> categories;
        private List<ServiceItemDTO> hotItems;
        private List<TechnicianDTO> recommended;
        private List<TechnicianDTO> express;
        private List<StoreDTO> stores;
    }

    @Data
    public static class CityVO implements Serializable {
        private String cityCode;
        private String cityName;

        public CityVO() {
        }

        public CityVO(String cityCode, String cityName) {
            this.cityCode = cityCode;
            this.cityName = cityName;
        }
    }
}
