package com.massage.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.massage.trade.entity.OrderFulfillLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 订单履约流水 Mapper
 */
@Mapper
public interface OrderFulfillLogMapper extends BaseMapper<OrderFulfillLog> {
}
