package com.massage.technician.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 技师可接时段表（t_technician_schedule，按具体日期排班）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_technician_schedule")
public class TechnicianSchedule extends BaseEntity {

    /** 技师 ID */
    private Long technicianId;

    /** 排班日期 */
    private LocalDate scheduleDate;

    /** 星期冗余：0-6 周日~周六（由日期推导，仅兼容历史数据） */
    private Integer weekday;

    /** 开始时间 HH:mm */
    private String startTime;

    /** 结束时间 HH:mm */
    private String endTime;
}
