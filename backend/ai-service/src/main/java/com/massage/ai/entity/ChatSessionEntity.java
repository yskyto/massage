package com.massage.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 客服会话（权威存储 MySQL 温层；Redis 热缓存过期后回源本表重建）
 */
@Data
@TableName("ai_chat_session")
public class ChatSessionEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 会话ID（业务主键，全局唯一） */
    private String conversationId;

    /** 用户ID */
    private Long userId;

    /** 状态：0=活跃 1=已归档 */
    private Integer status;

    /** 已落库消息数（seq_no 从 1 递增的依据） */
    private Integer messageCount;

    @TableLogic
    private Integer isDeleted;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
