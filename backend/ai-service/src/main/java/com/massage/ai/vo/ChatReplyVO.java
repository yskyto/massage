package com.massage.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.io.Serializable;

/** 客服对话响应 */
@Data
@AllArgsConstructor
public class ChatReplyVO implements Serializable {

    /** 会话 ID（续聊时回传） */
    private String conversationId;

    /** 客服回复内容 */
    private String reply;
}
