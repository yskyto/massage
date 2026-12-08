package com.massage.ops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 省市区县行政区划字典（massage_ops.t_region），数据来自国家统计局区划代码（2023）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_region")
public class Region extends BaseEntity {

    /** 行政区划代码（6 位，如 411300 南阳市 / 110000 北京市） */
    private String code;

    /** 名称（如 河南省 / 南阳市 / 卧龙区） */
    private String name;

    /** 层级：1 省 2 市 3 区县 */
    private Integer level;

    /** 上级行政区划代码（省级为空串） */
    private String parentCode;

    /** 展示顺序（小在前） */
    private Integer sort;

    /** 1 启用 0 停用 */
    private Integer status;
}
