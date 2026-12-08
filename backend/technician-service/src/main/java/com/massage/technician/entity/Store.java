package com.massage.technician.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 门店表（t_store）：技师的组织归属，技师可挂靠门店（store_id 可空 = 个人入驻技师）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_store")
public class Store extends BaseEntity {

    /** 门店名称 */
    private String storeName;

    /** 门店类型：0 普通入驻门店（唯一对外类型；历史 store_type=1 种子记录已隐藏不对外） */
    private Integer storeType;

    /** 所属城市编码 */
    private String cityCode;

    /** 门店评分（首页/列表展示） */
    private BigDecimal rating;

    /** 90日订单量（首页/列表展示） */
    private Integer orderCount;

    /** 组织树节点 ID（城市下门店展示） */
    private Long orgId;

    /** 门店地址 */
    private String address;

    /** 负责人姓名 */
    private String contactName;

    /** 负责人手机号 */
    private String contactPhone;

    /** 状态：1 启用 0 停用 */
    private Integer status;
}
