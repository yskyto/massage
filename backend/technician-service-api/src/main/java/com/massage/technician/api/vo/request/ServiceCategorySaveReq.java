package com.massage.technician.api.vo.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 服务分类新增/更新请求
 */
@Data
public class ServiceCategorySaveReq implements Serializable {

    /** 分类名 */
    private String name;

    /** 图标 URL */
    private String icon;

    /** 展示排序 */
    private Integer sort;

    /** 1上架 0下架（新增默认 1） */
    private Integer status;
}
