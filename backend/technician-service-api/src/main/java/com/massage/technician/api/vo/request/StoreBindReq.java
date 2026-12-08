package com.massage.technician.api.vo.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 技师挂靠门店请求（转移技师归属门店；门店必须存在且启用）
 */
@Data
public class StoreBindReq implements Serializable {

    /** 目标门店 ID */
    private Long storeId;
}
