package com.massage.technician.api.vo.request;

import lombok.Data;

import java.io.Serializable;

/**
 * 门店新增/更新请求
 */
@Data
public class StoreSaveReq implements Serializable {

    /** 门店名称 */
    private String storeName;

    /** 门店类型：0 普通入驻门店（默认，唯一开放类型） */
    private Integer storeType;

    /** 所属城市编码 */
    private String cityCode;

    /** 组织树节点 ID（城市下门店展示，可空） */
    private Long orgId;

    /** 门店地址 */
    private String address;

    /** 负责人姓名 */
    private String contactName;

    /** 负责人手机号 */
    private String contactPhone;

    /** 状态：1 启用 0 停用（新增默认 1） */
    private Integer status;
}
