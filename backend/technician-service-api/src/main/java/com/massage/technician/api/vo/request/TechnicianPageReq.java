package com.massage.technician.api.vo.request;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 技师分页查询请求（管理端 + C 端技师列表/推荐共用）
 */
@Data
public class TechnicianPageReq implements Serializable {

    private Integer page = 1;

    private Integer size = 20;

    /** 状态筛选：0待审核 1正常接单 2暂停接单 3封禁 4驳回待修改 */
    private Integer status;

    /** 在线状态筛选：0 下线 1 空闲在线（C 端浏览传 1 只展示可接单技师；null=不过滤，管理端可见全部） */
    private Integer onlineStatus;

    /** 城市编码筛选 */
    private String cityCode;

    /** 可见城市集合（数据权限，管理端注入；null/空=不按城市过滤，非空=IN） */
    private List<String> cityCodes;

    /** 可见门店集合（门店管理员数据权限，store_id IN 匹配；null/空=不按门店过滤） */
    private List<Long> storeIds;

    /** 关键词（昵称/手机号/真实姓名 模糊匹配） */
    private String keyword;

    /** 技能标签筛选：擅长项目精确匹配（逗号分隔的技能标签字段 like 匹配） */
    private String skillTag;

    /** 排序：default 默认(id 倒序) / rating 评分优先(avg_score desc) / recommend 推荐(评分 desc 且空闲在前) */
    private String sort;
}
