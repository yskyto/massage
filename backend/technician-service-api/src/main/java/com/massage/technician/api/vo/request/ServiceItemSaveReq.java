package com.massage.technician.api.vo.request;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 服务项目新增/更新请求
 */
@Data
public class ServiceItemSaveReq implements Serializable {

    /** 分类 ID */
    private Long categoryId;

    /** 项目名 */
    private String name;

    /** 时长（分钟） */
    private Integer durationMin;

    /** 价格（元） */
    private BigDecimal price;

    /** 项目介绍 */
    private String introduce;

    /** 1上架 0下架（新增默认 1） */
    private Integer status;
}
