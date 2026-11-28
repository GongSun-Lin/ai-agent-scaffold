package com.csl.domain.agent.model.valobj.enums;

/**
 * 工具执行方式。
 *
 * <p>用于在"保持原有 Spring AI 执行能力"和"由 ADK 执行工具（可触发工具回调）"之间快速切换。</p>
 *
 * @Author 陈世流
 * @Date 2026/11/28 19:30
 */
public enum ToolExecutionMode {

    /**
     * 原有能力：工具配置在 Spring AI 的 ChatModel 上，由 Spring AI 内部执行。
     * <p>ADK 的 beforeToolCallback/afterToolCallback 不会触发。</p>
     */
    SPRING_AI,

    /**
     * 新能力：工具适配为 ADK BaseTool 后注册到 LlmAgent，由 ADK 执行。
     * <p>可以触发 ADK 的 beforeToolCallback/afterToolCallback。</p>
     */
    ADK
}
