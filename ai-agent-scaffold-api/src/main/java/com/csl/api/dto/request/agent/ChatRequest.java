package com.csl.api.dto.request.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 创建对话请求
 */
@Data
@Schema(description = "创建对话请求")
public class ChatRequest {
    /**
     * 智能体 ID
     */
    @Schema(description = "智能体 ID")
    private String agentId;
    /**
     * 用户 ID
     */
    @Schema(description = "用户 ID")
    private String userId;
    /**
     * 会话 ID
     */
    @Schema(description = "会话 ID")
    private String sessionId;
    /**
     * 消息
     */
    @Schema(description = "消息")
    private String message;

}
