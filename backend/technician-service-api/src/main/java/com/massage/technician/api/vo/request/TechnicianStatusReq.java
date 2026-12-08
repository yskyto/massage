package com.massage.technician.api.vo.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 通用状态变更请求（上下架 / 在线状态切换）
 */
@Data
public class TechnicianStatusReq implements Serializable {

    /** 目标状态：项目 0下架/1上架；技师在线 0离线/1空闲/2服务中 */
    private Integer status;
}
