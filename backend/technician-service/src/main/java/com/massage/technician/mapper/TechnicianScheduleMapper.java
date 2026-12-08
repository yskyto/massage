package com.massage.technician.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.massage.technician.entity.TechnicianSchedule;
import org.apache.ibatis.annotations.Mapper;

/**
 * 技师可接时段 Mapper
 */
@Mapper
public interface TechnicianScheduleMapper extends BaseMapper<TechnicianSchedule> {
}
