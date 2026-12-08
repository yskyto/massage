package com.massage.ai.vo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/** 客服对话请求 */
@Data
public class ChatRequest implements Serializable {

    @NotBlank(message = "消息不能为空")
    private String message;

    /** 会话 ID；为空则新建会话，续聊传上次返回的 conversationId */
    private String conversationId;
}
