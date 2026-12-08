package com.massage.technician.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.massage.technician.entity.Technician;
import org.apache.ibatis.annotations.Mapper;

/**
 * 技师主表 Mapper
 */
@Mapper
public interface TechnicianMapper extends BaseMapper<Technician> {
}
