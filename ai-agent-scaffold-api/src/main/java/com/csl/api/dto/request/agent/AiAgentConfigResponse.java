package com.csl.api.dto.request.agent;

import lombok.Data;

/**
 * 智能体配置响应对象
 */
@Data
public class AiAgentConfigResponse {

    /**
     * 智能体ID
     */
    private String agentId;

    /**
     * 智能体名称
     */
    private String agentName;

    /**
     * 智能体描述
     */
    private String agentDesc;

}
