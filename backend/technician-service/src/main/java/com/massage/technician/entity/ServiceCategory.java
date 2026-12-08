package com.massage.technician.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 服务分类表（t_service_category）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_service_category")
public class ServiceCategory extends BaseEntity {

    /** 分类名 */
    private String name;

    /** 图标 URL */
    private String icon;

    /** 展示排序 */
    private Integer sort;

    /** 1上架 0下架 */
    private Integer status;
}
