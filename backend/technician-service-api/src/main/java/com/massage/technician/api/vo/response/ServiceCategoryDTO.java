package com.massage.technician.api.vo.response;

import lombok.Data;

import java.io.Serializable;

/**
 * 服务分类 DTO
 */
@Data
public class ServiceCategoryDTO implements Serializable {

    private Long id;

    /** 分类名：中式推拿/泰式SPA/精油SPA/理疗 */
    private String name;

    /** 图标 URL */
    private String icon;

    /** 展示排序 */
    private Integer sort;

    /** 1上架 0下架 */
    private Integer status;
}
