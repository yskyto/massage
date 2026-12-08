package com.massage.trade.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 订单信息 DTO（对外暴露）
 */
@Data
public class OrderDTO implements Serializable {

    private Long id;

    /** 业务订单编号 */
    private String orderNo;

    /** 下单用户 ID */
    private Long userId;

    /** 技师 ID */
    private Long technicianId;

    /** 冗余门店 ID */
    private Long storeId;

    /** 服务项目 ID */
    private Long serviceItemId;

    /** 服务项目名称快照 */
    private String serviceName;

    /** 服务分类 ID 快照 */
    private Long categoryId;

    /** 服务时长（分钟）快照 */
    private Integer durationMin;

    /** 服务城市编码（数据权限过滤维度） */
    private String cityCode;

    /** 订单类型：1 普通订单，2 加钟子订单 */
    private Integer orderType;

    /** 加钟父订单 ID */
    private Long parentOrderId;

    /** 预约日期 */
    private LocalDate bookDate;

    /** 预约开始时间 */
    private LocalTime bookStart;

    /** 预约结束时间 */
    private LocalTime bookEnd;

    /** 上门地址快照 */
    private String addressSnapshot;

    /** 联系人姓名 */
    private String contactName;

    /** 联系人手机号 */
    private String contactPhone;

    /** 订单总金额（原价） */
    private BigDecimal totalAmount;

    /** 优惠券抵扣金额 */
    private BigDecimal couponAmount;

    /** 用户实付金额 */
    private BigDecimal payAmount;

    /** 抽佣比例快照 */
    private BigDecimal commissionRatio;

    /** 订单状态：0 待支付 1 待接单 2 已接单 3 技师出发 4 技师到达 5 服务中 6 服务完成 7 待评价 8 已完成 9 已取消 10 退款中 11 已退款 */
    private Integer orderStatus;

    /** 支付状态：0 未支付 1 已支付 2 已退款 */
    private Integer payStatus;

    /** 支付时间 */
    private LocalDateTime payTime;

    /** 第三方支付单号 */
    private String transactionNo;

    /** 取消原因 */
    private String cancelReason;

    /** 取消时间 */
    private LocalDateTime cancelTime;

    /** 取消违约金 */
    private BigDecimal cancelFee;

    /** 退款状态：0 无 1 退款中 2 已退款 */
    private Integer refundStatus;

    /** 退款金额 */
    private BigDecimal refundAmount;

    /** 退款时间 */
    private LocalDateTime refundTime;

    /** 评价状态：0 未评价 1 已评价 */
    private Integer evaluateStatus;

    /** 服务完成时间 */
    private LocalDateTime completeTime;

    /** 订单完结时间 */
    private LocalDateTime finishTime;

    /** 订单备注 */
    private String remark;

    private LocalDateTime createTime;
}
