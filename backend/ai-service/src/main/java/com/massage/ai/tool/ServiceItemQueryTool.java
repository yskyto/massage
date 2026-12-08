package com.massage.ai.tool;

import com.massage.common.result.MassageResult;
import com.massage.technician.api.TechnicianFeignFacade;
import com.massage.technician.api.vo.response.ServiceItemDTO;
import com.massage.technician.api.vo.response.TechnicianDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 服务项目 / 技师信息查询工具（只读，公开数据无需登录上下文）。
 */
@Component
@RequiredArgsConstructor
public class ServiceItemQueryTool {

    private static final int MAX_SHOW = 10;

    private final TechnicianFeignFacade technicianFeignFacade;

    /** 查询在售服务项目（按分类可选） */
    @Tool(name = "queryServiceItems", description = "查询平台可预约的服务项目列表（名称/时长/价格，可按分类过滤，最多展示 10 项）。用户问有哪些服务、项目价格时使用。")
    public String queryServiceItems(@ToolParam(description = "服务分类 ID，可不传") Long categoryId) {
        MassageResult<List<ServiceItemDTO>> result = technicianFeignFacade.listItems(categoryId, 1);
        if (!result.isSuccess() || result.getData() == null || result.getData().isEmpty()) {
            return "暂无可预约的服务项目。";
        }
        List<ServiceItemDTO> items = result.getData();
        StringBuilder sb = new StringBuilder("可预约服务项目：\n");
        for (int i = 0; i < Math.min(items.size(), MAX_SHOW); i++) {
            ServiceItemDTO item = items.get(i);
            sb.append(String.format("- %s（%s）：%d 分钟，%.2f 元\n",
                    item.getName(), item.getCategoryName(), item.getDurationMin(), item.getPrice()));
        }
        if (items.size() > MAX_SHOW) {
            sb.append("- 等共 ").append(items.size()).append(" 项");
        }
        return sb.toString();
    }

    /** 查询单个技师资料 */
    @Tool(name = "queryTechnician", description = "查询单个技师资料：昵称、所属门店、擅长技能、评分、信用分、单量。用户问某个技师怎么样/是谁时使用。")
    public String queryTechnician(@ToolParam(description = "技师 ID") Long technicianId) {
        MassageResult<TechnicianDTO> result = technicianFeignFacade.getById(technicianId);
        if (!result.isSuccess() || result.getData() == null) {
            return "未查询到该技师信息。";
        }
        TechnicianDTO t = result.getData();
        String skills = (t.getSkillTags() == null || t.getSkillTags().isEmpty())
                ? "未设置" : String.join("、", t.getSkillTags());
        return String.format("技师 %s（ID %d）：%s；擅长：%s；评分 %.1f，信用分 %d，获赞 %d，90 日单量 %d",
                t.getNickname(), t.getId(),
                t.getStoreName() != null ? "所属门店「" + t.getStoreName() + "」" : "个人技师",
                skills,
                t.getAvgScore() != null ? t.getAvgScore() : 0,
                t.getCreditScore(),
                t.getLikeCount(),
                t.getOrderCount());
    }
}
