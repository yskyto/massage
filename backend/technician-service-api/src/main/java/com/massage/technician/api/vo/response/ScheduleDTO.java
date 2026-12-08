package com.massage.technician.api.vo.response;

import lombok.Data;

import java.io.Serializable;

/**
 * 可接时段（date: YYYY-MM-DD 具体排班日期；时间 HH:mm 半开区间 [start,end)）
 */
@Data
public class ScheduleDTO implements Serializable {

    /** 排班日期 YYYY-MM-DD */
    private String date;

    /** 开始时间 HH:mm */
    private String startTime;

    /** 结束时间 HH:mm */
    private String endTime;
}
