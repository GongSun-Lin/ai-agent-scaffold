package com.csl.api.dto.request.agent;

import lombok.Data;

/**
 * 创建对话请求
 */
@Data
public class ChatRequest {
    /**
     * 智能体 ID
     */
    private String agentId;
    /**
     * 用户 ID
     */
    private String userId;
    /**
     * 会话 ID
     */
    private String sessionId;
    /**
     * 消息
     */
    private String message;

}
