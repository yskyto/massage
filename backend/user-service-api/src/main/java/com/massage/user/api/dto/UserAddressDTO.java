package com.massage.user.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户上门地址 DTO（内部 RPC 使用，供交易域下单引用地址）
 */
@Data
public class UserAddressDTO implements Serializable {

    private Long id;

    /** 城市编码 */
    private String cityCode;

    /** 详细上门地址 */
    private String addressDetail;

    /** 经度 */
    private BigDecimal longitude;

    /** 纬度 */
    private BigDecimal latitude;

    /** 联系人 */
    private String contactName;

    /** 联系电话 */
    private String contactPhone;

    /** 是否默认地址：0 否，1 是 */
    private Integer isDefault;

    private LocalDateTime createTime;
}
