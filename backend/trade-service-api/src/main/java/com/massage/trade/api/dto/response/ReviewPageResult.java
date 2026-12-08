package com.massage.trade.api.dto.response;

import com.massage.trade.api.dto.ReviewDTO;
import lombok.Data;

import java.util.List;

/**
 * 技师评价分页结果（C 端技师主页评价列表）
 */
@Data
public class ReviewPageResult {

    private Long total;

    private List<ReviewDTO> list;
}
