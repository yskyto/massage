package com.massage.ops.api.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 省市区县行政区划字典项（massage_ops.t_region）
 */
@Data
public class RegionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    /** 行政区划代码（6 位，如 411300 南阳市 / 110000 北京市） */
    private String code;

    /** 名称（如 河南省 / 南阳市 / 卧龙区） */
    private String name;

    /** 层级：1 省 2 市 3 区县 */
    private Integer level;

    /** 上级行政区划代码（省级为空串） */
    private String parentCode;
}
