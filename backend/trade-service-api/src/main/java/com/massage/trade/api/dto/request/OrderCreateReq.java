package com.massage.trade.api.dto.request;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 创建订单请求（C 端下单/聚合层转发）：
 * technicianId 为空 = 平台智能派单；非空 = 用户自选技师。
 */
@Data
public class OrderCreateReq implements Serializable {

    /** 下单用户 ID */
    private Long userId;

    /** 自选技师 ID（空 = 智能派单） */
    private Long technicianId;

    /** 服务城市编码 */
    private String cityCode;

    /** 服务项目 ID */
    private Long serviceItemId;

    /** 预约日期 */
    private LocalDate bookDate;

    /** 预约开始时间 */
    private LocalTime bookStart;

    /** 预约结束时间（可选，缺省按服务时长推算） */
    private LocalTime bookEnd;

    /** 上门地址快照（省市区+详细地址） */
    private String addressSnapshot;

    /** 联系人姓名 */
    private String contactName;

    /** 联系人手机号 */
    private String contactPhone;

    /** 订单备注 */
    private String remark;

    /** 优惠券 ID（可选，E1：下单用券；占用失败则下单失败） */
    private Long couponId;
}
