package com.massage.trade.facade;

import com.massage.trade.api.dto.OrderDTO;
import com.massage.user.api.dto.UserDTO;
import lombok.Data;

import java.io.Serializable;

/**
 * 订单 + 用户聚合 VO（trade-service 内部展示对象，不进 api 包，避免 api 包互依）。
 */
@Data
public class OrderWithUserVO implements Serializable {

    private OrderDTO order;
    private UserDTO user;
}
