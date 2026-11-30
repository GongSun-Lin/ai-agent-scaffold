package com.csl.domain.agent.service.armory.node;

import com.csl.domain.agent.model.entity.ArmoryCommandEntity;
import com.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import com.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import com.csl.domain.agent.model.valobj.enums.ToolExecutionMode;
import com.csl.domain.agent.service.armory.AbstractArmorySupport;
import com.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import com.csl.domain.agent.service.armory.matter.mcp.client.IToolMcpCreateService;
import com.csl.domain.agent.service.armory.matter.mcp.client.factory.DefaultMcpClientFactory;
import com.csl.domain.agent.service.armory.matter.patch.IgnoredParameterToolCallback;
import com.csl.domain.agent.service.armory.matter.skill.IToolSkillsCreateService;
import com.csl.wrench3.design.framework.tree.StrategyHandler;
import com.openai.client.OpenAIClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * @Author 陈世流
 * @Date 2026/11/27 13:41
 * @Description: 会话模型节点
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatModelNode extends AbstractArmorySupport {
    private final AgentNode agentNode;
    private final DefaultMcpClientFactory defaultMcpClientFactory;
    private final IToolSkillsCreateService toolSkillsCreateService;

    /**
     * 业务流程受理(模板方法,子类必实现)。
     *
     * <p>节点核心业务:处理自身业务逻辑(可读取 {@link com.csl.wrench3.design.framework.tree.Context} 中异步加载的数据),
     * 若存在下层分支,通过调用 {@link #router} 将流程递归转交给子节点,
     * 并将子节点结果作为本节点结果向上返回;叶子节点直接返回业务结果,不再递归。</p>
     *
     * @param requestParameter 入参
     * @param dynamicContext   上下文
     * @return 本节点(或其子树)业务处理结果
     * @throws Exception 业务处理异常
     */
    @Override
    protected AiAgentRegisterVO doApply(ArmoryCommandEntity requestParameter, DefaultArmoryFactory.DynamicContext dynamicContext) throws Exception {
        log.info("Ai Agent 装配操作 - ChatModelNode");
        // 获取上个节点流转的 OpenAI SDK 客户端
        OpenAIClient openAiClient = dynamicContext.getOpenAiClient();
        // 获取配置信息
        AiAgentConfigTableVO aiAgentConfigTableVO = requestParameter.getAiAgentConfigTableVO();
        // 获取会话模型配置
        AiAgentConfigTableVO.Module.ChatModel chatModelConfig = aiAgentConfigTableVO.getModule().getChatModel();

        // 构建 MCP 客户端 (工厂)
        List<ToolCallback> toolCallbackList = new ArrayList<>();
        List<AiAgentConfigTableVO.Module.ChatModel.ToolMcp> toolMcpList = chatModelConfig.getToolMcpList();
        if (CollectionUtils.isNotEmpty(toolMcpList)) {
            for (AiAgentConfigTableVO.Module.ChatModel.ToolMcp toolMcp : toolMcpList) {
                IToolMcpCreateService toolMcpCreateService = defaultMcpClientFactory.getToolMcpCreateService(toolMcp);
                ToolCallback[] toolCallbacks = toolMcpCreateService.buildToolCallback(toolMcp);

                // 部分 MCP 服务声明了当前应用无权限使用的可选参数，大模型自动填充会导致服务端报错，
                // 这里按配置在调用前剔除这些参数（两种执行模式都生效）。
                Set<String> ignoredParameters = CollectionUtils.isEmpty(toolMcp.getIgnoredParameters())
                        ? Set.of() : new HashSet<>(toolMcp.getIgnoredParameters());

                for (ToolCallback toolCallback : toolCallbacks) {
                    toolCallbackList.add(ignoredParameters.isEmpty()
                            ? toolCallback
                            : new IgnoredParameterToolCallback(toolCallback, ignoredParameters));
                }
            }
        }

        // 构建 skills 服务
        List<AiAgentConfigTableVO.Module.ChatModel.ToolSkills> toolSkillsList = chatModelConfig.getToolSkillsList();
        if (CollectionUtils.isNotEmpty(toolSkillsList)) {
            for (AiAgentConfigTableVO.Module.ChatModel.ToolSkills toolSkills : toolSkillsList) {
                ToolCallback[] toolCallbacks = toolSkillsCreateService.buildToolCallbacks(toolSkills);
                toolCallbackList.addAll(List.of(toolCallbacks));
            }
        }

        // OpenAI 兼容接口要求 function name 唯一；MCP / skills / 本地工具可能返回同名定义，
        // 这里按名称去重（保留第一个），否则请求会报 400: Tool names must be unique。
        Map<String, ToolCallback> uniqueToolCallbacks = new LinkedHashMap<>();
        for (ToolCallback toolCallback : toolCallbackList) {
            String toolName = toolCallback.getToolDefinition().name();
            if (uniqueToolCallbacks.putIfAbsent(toolName, toolCallback) != null) {
                log.warn("检测到重复工具名 [{}]，已忽略重复定义", toolName);
            }
        }
        toolCallbackList = new ArrayList<>(uniqueToolCallbacks.values());
        log.info("Ai Agent 装配工具列表: {}", uniqueToolCallbacks.keySet());

        // 工具执行方式：默认保持原有能力（由 Spring AI 内部执行）
        ToolExecutionMode toolExecutionMode = chatModelConfig.getToolExecutionMode() == null
                ? ToolExecutionMode.SPRING_AI : chatModelConfig.getToolExecutionMode();
        // 存储工具执行方式，供后续节点使用
        dynamicContext.setToolExecutionMode(toolExecutionMode);
        // 存储工具回调列表，供 AgentNode 在 ADK 模式下适配成 BaseTool
        dynamicContext.setToolCallbackList(toolCallbackList);

        OpenAiChatOptions.Builder optionsBuilder = OpenAiChatOptions.builder()
                .model(chatModelConfig.getModelName());
        // 工具不要写进 ChatModel 的默认 options：
        // - SPRING_AI 模式由 ToolExecutingChatModel 通过 ChatClient.defaultToolCallbacks 注入一次；
        // - ADK 模式由 SpringAiLlm 从 LlmRequest.tools() 注入。
        // 否则 ChatClient 组装请求时会同时合并 ChatModel 默认 options 与 Prompt options，工具重复声明，
        // OpenAI 兼容接口会返回 400: Tool names must be unique。
        // 另外 Spring AI 2.1 已移除 internalToolExecutionEnabled，ChatModel 不再内部执行工具。

        // 创建会话模型
        ChatModel chatModel = OpenAiChatModel.builder()
                .openAiClient(openAiClient)
                .openAiClientAsync(openAiClient.async())
                .options(optionsBuilder.build())
                .build();
        // 存储到上下文,供后续节点使用
        dynamicContext.setChatModel(chatModel);
        return router(requestParameter, dynamicContext);
    }

    /**
     * 获取待执行策略(下一跳节点处理器)。
     *
     * <p>典型实现:读取 {@code dynamicContext} 中共享的数据(如异步加载的账户标签、
     * 授信状态、用户等级),结合入参做规则判断,返回对应的子节点
     * {@link StrategyHandler};若当前节点是叶子节点(无后续分支),返回
     * {@code defaultStrategyHandler} 或 {@code null} 表示链路终止。</p>
     *
     * @param requestParameter 入参
     * @param dynamicContext   上下文(节点间传递、共享的数据)
     * @return 下一跳策略处理器;返回 null 时由路由器的默认处理器兜底
     * @throws Exception 选路过程中可能抛出的异常(如依赖数据缺失)
     */
    @Override
    public StrategyHandler<ArmoryCommandEntity, DefaultArmoryFactory.DynamicContext, AiAgentRegisterVO> get(ArmoryCommandEntity requestParameter, DefaultArmoryFactory.DynamicContext dynamicContext) throws Exception {
        return agentNode;
    }
}
