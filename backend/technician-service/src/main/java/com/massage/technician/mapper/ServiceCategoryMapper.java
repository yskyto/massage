package com.massage.technician.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.massage.technician.entity.ServiceCategory;
import org.apache.ibatis.annotations.Mapper;

/**
 * 服务分类 Mapper
 */
@Mapper
public interface ServiceCategoryMapper extends BaseMapper<ServiceCategory> {
}
