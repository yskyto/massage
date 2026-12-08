package com.massage.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 客服消息（幂等键：conversation_id + seq_no，异步落库并发/重试不产生重复）
 */
@Data
@TableName("ai_chat_message")
public class ChatMessageEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String conversationId;

    /** 会话内消息序号（幂等键） */
    private Integer seqNo;

    /** 角色：user / assistant / system */
    private String role;

    private String content;

    /** 消息 token 估算 */
    private Integer tokenCount;

    @TableLogic
    private Integer isDeleted;

    private LocalDateTime createdAt;
}
