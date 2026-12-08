package com.massage.technician.api.vo.response;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 技师分页结果
 */
@Data
public class TechnicianPageResult implements Serializable {

    private Long total;

    private List<TechnicianDTO> records;
}
