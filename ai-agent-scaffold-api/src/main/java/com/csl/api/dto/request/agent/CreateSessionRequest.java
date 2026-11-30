package com.csl.api.dto.request.agent;

import lombok.Data;

/**
 * 创建会话请求
 */
@Data
public class CreateSessionRequest {
    /**
     * 智能体ID
     */
    private String agentId;

    /**
     * 用户ID
     */
    private String userId;

}
