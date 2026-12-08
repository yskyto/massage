package com.massage.trade.entity;

import com.massage.common.entity.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 订单实体（massage_trade.t_order）：city_code 为数据权限过滤维度。
 * 状态机：0待支付 1待接单 2已接单 3技师出发 4技师到达 5服务中 6服务完成 7待评价 8已完成 9已取消 10退款中 11已退款。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_order")
public class Order extends BaseEntity {

    /** 业务订单编号（雪花ID字符串），唯一 */
    private String orderNo;

    /** 下单用户 ID */
    private Long userId;

    /** 技师 ID，派单/接单成功后写入 */
    private Long technicianId;

    /** 冗余门店 ID（技师挂靠门店时同步），可空 */
    private Long storeId;

    /** 服务项目 ID */
    private Long serviceItemId;

    /** 服务项目名称快照 */
    private String serviceName;

    /** 服务分类 ID 快照（运营筛选） */
    private Long categoryId;

    /** 服务时长（分钟）快照 */
    private Integer durationMin;

    /** 服务城市编码（数据权限过滤维度） */
    private String cityCode;

    /** 订单类型：1 用户自选技师 / 2 智能派单 / 3 加钟子订单（parentOrderId 关联父单） */
    private Integer orderType;

    /** 加钟订单关联父订单 ID */
    private Long parentOrderId;

    /** 预约日期 */
    private LocalDate bookDate;

    /** 预约开始时间 */
    private LocalTime bookStart;

    /** 预约结束时间 */
    private LocalTime bookEnd;

    /** 上门地址快照（省市区+详细地址） */
    private String addressSnapshot;

    /** 联系人姓名 */
    private String contactName;

    /** 联系人手机号 */
    private String contactPhone;

    /** 订单总金额（原价） */
    private BigDecimal totalAmount;

    /** 优惠券抵扣金额（预留，E 阶段接入） */
    private BigDecimal couponAmount;

    /** 用户实付金额 */
    private BigDecimal payAmount;

    /** 抽佣比例快照（技师结算用） */
    private BigDecimal commissionRatio;

    /** 订单状态 */
    private Integer orderStatus;

    /** 支付状态：0 未支付 1 已支付 2 已退款 */
    private Integer payStatus;

    /** 支付时间 */
    private LocalDateTime payTime;

    /** 第三方支付单号（微信） */
    private String transactionNo;

    /** 取消原因 */
    private String cancelReason;

    /** 取消时间 */
    private LocalDateTime cancelTime;

    /** 取消违约金（扣除金额） */
    private BigDecimal cancelFee;

    /** 退款状态：0 无退款 1 退款中 2 已退款 */
    private Integer refundStatus;

    /** 退款金额 */
    private BigDecimal refundAmount;

    /** 退款时间 */
    private LocalDateTime refundTime;

    /** 评价状态：0 未评价 1 已评价 */
    private Integer evaluateStatus;

    /** 服务完成时间 */
    private LocalDateTime completeTime;

    /** 订单完结时间（评价提交或超时） */
    private LocalDateTime finishTime;

    /** 订单备注 */
    private String remark;
}
