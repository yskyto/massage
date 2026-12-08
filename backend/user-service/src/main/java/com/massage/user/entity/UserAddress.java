package com.massage.user.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 用户上门地址（t_user_address）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_user_address")
public class UserAddress extends BaseEntity {

    /** 用户 ID */
    private Long userId;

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
}
