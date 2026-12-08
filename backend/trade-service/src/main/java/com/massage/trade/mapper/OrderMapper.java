package com.massage.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.massage.trade.entity.Order;
import org.apache.ibatis.annotations.Mapper;

/**
 * 订单 Mapper
 */
@Mapper
public interface OrderMapper extends BaseMapper<Order> {
}
