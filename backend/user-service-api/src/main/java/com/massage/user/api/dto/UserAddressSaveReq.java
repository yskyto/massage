package com.massage.user.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * C 端地址保存请求（纯 DTO：新增/更新共用，更新时归属由 userId+id 校验）
 */
@Data
public class UserAddressSaveReq implements Serializable {

    /** 城市编码 */
    private String cityCode;

    /** 详细地址 */
    private String addressDetail;

    private BigDecimal longitude;

    private BigDecimal latitude;

    /** 联系人 */
    private String contactName;

    /** 联系电话 */
    private String contactPhone;

    /** 是否默认地址：0 否，1 是 */
    private Integer isDefault;
}
