package com.massage.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.massage.trade.api.dto.CityHeatDTO;
import com.massage.trade.api.dto.DashboardSummaryDTO;
import com.massage.trade.api.dto.FunnelDTO;
import com.massage.trade.api.dto.TrendPointDTO;
import com.massage.trade.entity.Order;
import com.massage.trade.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * BI 看板统计（F1）：概览汇总 / 近 N 天趋势 / 城市热力 / 订单漏斗。
 * 数据均来自 t_order（下单即入漏斗；GMV 按已支付订单 pay_amount 统计）。
 * 当前数据量小，采用全量加载内存聚合；数据量上来后替换为 SQL GROUP BY / 数仓。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final OrderMapper orderMapper;

    /** 概览汇总：全量/今日/昨日的订单量与 GMV */
    public DashboardSummaryDTO summary() {
        List<Order> all = allOrders();
        DashboardSummaryDTO dto = new DashboardSummaryDTO();
        dto.setOrderCountTotal((long) all.size());
        dto.setGmvTotal(gmv(all));

        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        List<Order> todayList = all.stream().filter(o -> isDate(o, today)).toList();
        List<Order> yestList = all.stream().filter(o -> isDate(o, yesterday)).toList();
        dto.setOrderCountToday((long) todayList.size());
        dto.setGmvToday(gmv(todayList));
        dto.setOrderCountYesterday((long) yestList.size());
        dto.setGmvYesterday(gmv(yestList));
        return dto;
    }

    /** 近 N 天趋势：按日订单量 + GMV（无订单日补 0） */
    public List<TrendPointDTO> trend(Integer days) {
        int n = days == null || days < 1 ? 7 : Math.min(days, 90);
        LocalDate start = LocalDate.now().minusDays(n - 1L);
        List<Order> inRange = allOrders().stream()
                .filter(o -> o.getCreateTime() != null && !o.getCreateTime().toLocalDate().isBefore(start))
                .toList();
        Map<LocalDate, List<Order>> byDay = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            byDay.put(start.plusDays(i), new ArrayList<>());
        }
        inRange.forEach(o -> {
            List<Order> list = byDay.get(o.getCreateTime().toLocalDate());
            if (list != null) list.add(o);
        });
        List<TrendPointDTO> out = new ArrayList<>();
        byDay.forEach((date, orders) -> {
            TrendPointDTO p = new TrendPointDTO();
            p.setDate(date.toString());
            p.setOrderCount((long) orders.size());
            p.setGmv(gmv(orders));
            out.add(p);
        });
        return out;
    }

    /** 城市热力：按 city_code 聚合订单量 + GMV，取 Top N */
    public List<CityHeatDTO> cityHeat(Integer top) {
        int n = top == null || top < 1 ? 10 : Math.min(top, 50);
        Map<String, List<Order>> byCity = new LinkedHashMap<>();
        allOrders().forEach(o -> byCity.computeIfAbsent(o.getCityCode(), k -> new ArrayList<>()).add(o));
        List<CityHeatDTO> list = byCity.entrySet().stream().map(e -> {
            CityHeatDTO c = new CityHeatDTO();
            c.setCityCode(e.getKey());
            c.setOrderCount((long) e.getValue().size());
            c.setGmv(gmv(e.getValue()));
            return c;
        }).sorted((a, b) -> Long.compare(b.getOrderCount(), a.getOrderCount())).limit(n).toList();
        return list;
    }

    /** 订单漏斗：下单 → 支付 → 接单 → 完成 */
    public List<FunnelDTO> funnel() {
        List<Order> all = allOrders();
        List<FunnelDTO> out = new ArrayList<>();
        out.add(funnel("order", "下单", (long) all.size()));
        out.add(funnel("paid", "支付", all.stream().filter(o -> o.getPayStatus() != null && o.getPayStatus() == 1).count()));
        out.add(funnel("accepted", "接单", all.stream().filter(o -> o.getOrderStatus() != null && o.getOrderStatus() >= 2).count()));
        out.add(funnel("finished", "完成", all.stream().filter(o -> o.getOrderStatus() != null
                && (o.getOrderStatus() == 7 || o.getOrderStatus() == 8)).count()));
        return out;
    }

    private FunnelDTO funnel(String step, String name, long count) {
        FunnelDTO f = new FunnelDTO();
        f.setStep(step);
        f.setName(name);
        f.setCount(count);
        return f;
    }

    private boolean isDate(Order o, LocalDate date) {
        return o.getCreateTime() != null && o.getCreateTime().toLocalDate().equals(date);
    }

    private BigDecimal gmv(List<Order> orders) {
        return orders.stream().filter(o -> o.getPayStatus() != null && o.getPayStatus() == 1)
                .map(o -> o.getPayAmount() == null ? BigDecimal.ZERO : o.getPayAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private List<Order> allOrders() {
        return orderMapper.selectList(new LambdaQueryWrapper<Order>().eq(Order::getIsDeleted, 0));
    }
}
