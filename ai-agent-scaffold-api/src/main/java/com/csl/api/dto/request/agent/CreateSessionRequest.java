package com.csl.api.dto.request.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 创建会话请求
 */
@Data
@Schema(description = "创建会话请求")
public class CreateSessionRequest {
    /**
     * 智能体ID
     */
    @Schema(description = "智能体ID")
    private String agentId;

    /**
     * 用户ID
     */
    @Schema(description = "用户ID")
    private String userId;

}
