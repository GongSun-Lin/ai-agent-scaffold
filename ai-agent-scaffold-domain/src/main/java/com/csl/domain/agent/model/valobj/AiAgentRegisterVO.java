package com.csl.domain.agent.model.valobj;

import com.google.adk.runner.InMemoryRunner;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * @Description: Agent 注册参数对象
 * @Author: 陈世流
 * @Date: 2026/11/26 16:16
 */
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AiAgentRegisterVO {
    /**
     * 应用名称
     */
    private String appName;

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

    /**
     * 智能体执行对象
     */
    private InMemoryRunner runner;
}
