package com.massage.ops.api.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 通用状态变更请求（上下架等）
 */
@Data
public class StatusSaveReq implements Serializable {

    /** 目标状态：1 上架/启用 0 下架/停用 */
    private Integer status;
}
