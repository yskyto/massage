package com.massage.ops.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.massage.ops.entity.Region;
import org.apache.ibatis.annotations.Mapper;

/**
 * 省市区县行政区划字典 Mapper
 */
@Mapper
public interface RegionMapper extends BaseMapper<Region> {
}
