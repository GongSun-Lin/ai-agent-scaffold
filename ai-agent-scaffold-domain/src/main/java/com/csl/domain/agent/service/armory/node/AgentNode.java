package com.csl.domain.agent.service.armory.node;

import com.csl.domain.agent.model.entity.ArmoryCommandEntity;
import com.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import com.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import com.csl.domain.agent.model.valobj.enums.ToolExecutionMode;
import com.csl.domain.agent.service.armory.AbstractArmorySupport;
import com.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import com.csl.domain.agent.service.armory.matter.patch.SpringAiLlm;
import com.csl.domain.agent.service.armory.matter.patch.SpringAiTool;
import com.csl.domain.agent.service.armory.matter.patch.ToolExecutingChatModel;
import com.csl.wrench3.design.framework.tree.Context;
import com.csl.wrench3.design.framework.tree.StrategyHandler;
import com.google.adk.agents.LlmAgent;
import com.google.adk.models.springai.SpringAI;
import com.google.adk.tools.BaseTool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @Author 陈世流
 * @Date 2026/11/27 16:10
 * @Description: 智能体装配节点
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AgentNode extends AbstractArmorySupport {
    private final AgentWorkflowNode agentWorkflowNode;

    /**
     * 业务流程受理(模板方法,子类必实现)。
     *
     * <p>节点核心业务:处理自身业务逻辑(可读取 {@link Context} 中异步加载的数据),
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
        log.info("Ai Agent 装配操作 - AgentNode");
        ChatModel chatModel = dynamicContext.getChatModel();

        AiAgentConfigTableVO aiAgentConfigTableVO = requestParameter.getAiAgentConfigTableVO();
        List<AiAgentConfigTableVO.Module.Agent> agentList = aiAgentConfigTableVO.getModule().getAgents();
        // 工具执行方式：默认保持原有能力（由 Spring AI 内部执行）
        ToolExecutionMode toolExecutionMode = dynamicContext.getToolExecutionMode() == null
                ? ToolExecutionMode.SPRING_AI : dynamicContext.getToolExecutionMode();

        // ADK 模式：把 Spring AI 的 ToolCallback 适配成 ADK BaseTool
        List<BaseTool> adkTools = toolExecutionMode == ToolExecutionMode.ADK
                ? dynamicContext.getToolCallbackList().stream()
                    .map(SpringAiTool::new)
                    .map(tool -> (BaseTool) tool)
                    .toList()
                : List.of();

        for (AiAgentConfigTableVO.Module.Agent agentConfig : agentList) {
            LlmAgent.Builder agentBuilder = LlmAgent.builder()
                    .name(agentConfig.getName())
                    .description(agentConfig.getDescription())
                    // 系统提示词
                    .instruction(agentConfig.getInstruction())
                    // AI 回答的键名 通过这个获取输出结果
                    .outputKey(agentConfig.getOutputKey());

            if (toolExecutionMode == ToolExecutionMode.ADK) {
                // 新能力：工具注册到 LlmAgent，由 ADK 执行，可触发工具回调
                agentBuilder.model(new SpringAiLlm(chatModel))
                        .tools(adkTools);
            } else {
                // 原有能力：工具配置在 ChatModel 上，由 Spring AI 执行。
                // Spring AI 2.1 起 ChatModel 不再内部执行工具，需用 ToolExecutingChatModel 恢复工具循环。
                agentBuilder.model(new SpringAI(
                        new ToolExecutingChatModel(chatModel, dynamicContext.getToolCallbackList())));
            }

            dynamicContext.getAgentGroups().put(agentConfig.getName(), agentBuilder.build());
        }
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
        return agentWorkflowNode;
    }
}
