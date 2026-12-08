package com.massage.ai.rag;

/**
 * RAG 服务不可用/异常（上层工具捕获后降级为友好提示，不让 RAG 故障拖垮整个客服会话）。
 */
public class RagUnavailableException extends RuntimeException {

    public RagUnavailableException(String message) {
        super(message);
    }

    public RagUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
