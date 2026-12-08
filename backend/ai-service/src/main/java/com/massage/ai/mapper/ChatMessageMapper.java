package com.massage.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.massage.ai.entity.ChatMessageEntity;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ChatMessageMapper extends BaseMapper<ChatMessageEntity> {
}
