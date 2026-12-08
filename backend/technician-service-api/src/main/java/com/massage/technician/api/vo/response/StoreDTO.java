package com.massage.technician.api.vo.response;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 门店信息 DTO
 */
@Data
public class StoreDTO implements Serializable {

    private Long id;

    /** 门店名称 */
    private String storeName;

    /** 门店类型：0 普通入驻门店（唯一对外类型；历史 store_type=1 种子记录已隐藏） */
    private Integer storeType;

    /** 所属城市编码 */
    private String cityCode;

    /** 门店评分（首页/列表展示） */
    private BigDecimal rating;

    /** 90日订单量（首页/列表展示） */
    private Integer orderCount;

    /** 认证技师数（挂靠技师中 status=1 的数量，首页门店卡展示） */
    private Integer technicianCount;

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

    private LocalDateTime createTime;
}
