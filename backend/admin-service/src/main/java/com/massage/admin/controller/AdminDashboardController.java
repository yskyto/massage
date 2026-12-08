package com.massage.admin.controller;

import com.massage.admin.auth.RequirePerm;
import com.massage.common.result.MassageResult;
import com.massage.ops.api.OpsFeignFacade;
import com.massage.ops.api.dto.RegionDTO;
import com.massage.technician.api.TechnicianFeignFacade;
import com.massage.trade.api.TradeFeignFacade;
import com.massage.trade.api.dto.CityHeatDTO;
import com.massage.trade.api.dto.DashboardSummaryDTO;
import com.massage.trade.api.dto.FunnelDTO;
import com.massage.trade.api.dto.TrendPointDTO;
import com.massage.user.api.UserFeignFacade;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端 BI 看板（F1）：聚合三域统计。
 * 订单维度（trade-service 概览/趋势/城市热力/漏斗） + 用户数（user-service）+ 技师数（technician-service）；
 * 城市热力补城市名称（ops 省市区县字典）。全部接口 dashboard:view 鉴权。
 */
@RestController
@RequestMapping("/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

    private static final String PERM_DASHBOARD_VIEW = "dashboard:view";

    /** 看板概览聚合 VO：订单/GMV（trade）+ 用户数（user）+ 技师数（technician） */
    @Data
    public static class AdminDashboardVO {
        private Long orderCountTotal;
        private Long orderCountToday;
        private Long orderCountYesterday;
        private java.math.BigDecimal gmvTotal;
        private java.math.BigDecimal gmvToday;
        private java.math.BigDecimal gmvYesterday;
        private Long userCount;
        private Long technicianCount;
    }

    private final TradeFeignFacade tradeFeignFacade;
    private final UserFeignFacade userFeignFacade;
    private final TechnicianFeignFacade technicianFeignFacade;
    private final OpsFeignFacade opsFeignFacade;

    /** 概览汇总（订单/GMV + 用户数 + 技师数） */
    @RequirePerm(PERM_DASHBOARD_VIEW)
    @GetMapping("/summary")
    public MassageResult<AdminDashboardVO> summary() {
        DashboardSummaryDTO s = tradeFeignFacade.dashboardSummary().getData();
        AdminDashboardVO vo = new AdminDashboardVO();
        vo.setOrderCountTotal(s.getOrderCountTotal());
        vo.setOrderCountToday(s.getOrderCountToday());
        vo.setOrderCountYesterday(s.getOrderCountYesterday());
        vo.setGmvTotal(s.getGmvTotal());
        vo.setGmvToday(s.getGmvToday());
        vo.setGmvYesterday(s.getGmvYesterday());
        vo.setUserCount(userFeignFacade.countUsers().getData());
        vo.setTechnicianCount(technicianFeignFacade.countTechnicians().getData());
        return MassageResult.success(vo);
    }

    /** 近 N 天趋势（订单量 + GMV） */
    @RequirePerm(PERM_DASHBOARD_VIEW)
    @GetMapping("/trend")
    public MassageResult<List<TrendPointDTO>> trend(@RequestParam(value = "days", defaultValue = "7") Integer days) {
        return tradeFeignFacade.dashboardTrend(days);
    }

    /** 城市热力（补城市名称） */
    @RequirePerm(PERM_DASHBOARD_VIEW)
    @GetMapping("/city-heat")
    public MassageResult<List<CityHeatDTO>> cityHeat(@RequestParam(value = "top", defaultValue = "10") Integer top) {
        List<CityHeatDTO> list = tradeFeignFacade.dashboardCityHeat(top).getData();
        if (list != null) {
            for (CityHeatDTO c : list) {
                if (c.getCityCode() == null || c.getCityCode().isBlank()) {
                    c.setCityName("未指定");
                    continue;
                }
                MassageResult<RegionDTO> r = opsFeignFacade.getRegionByCode(c.getCityCode());
                RegionDTO region = r == null ? null : r.getData();
                c.setCityName(region == null ? c.getCityCode() : region.getName());
            }
        }
        return MassageResult.success(list);
    }

    /** 订单漏斗：下单 → 支付 → 接单 → 完成 */
    @RequirePerm(PERM_DASHBOARD_VIEW)
    @GetMapping("/funnel")
    public MassageResult<List<FunnelDTO>> funnel() {
        return tradeFeignFacade.dashboardFunnel();
    }
}
