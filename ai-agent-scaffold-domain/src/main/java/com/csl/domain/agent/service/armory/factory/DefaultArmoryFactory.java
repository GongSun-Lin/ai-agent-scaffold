package com.csl.domain.agent.service.armory.factory;

import com.csl.domain.agent.model.entity.ArmoryCommandEntity;
import com.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import com.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import com.csl.domain.agent.service.armory.node.RootNode;
import com.csl.wrench3.design.framework.tree.Context;
import com.csl.wrench3.design.framework.tree.StrategyHandler;
import com.google.adk.agents.BaseAgent;
import com.google.adk.agents.SequentialAgent;
import lombok.*;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.MapUtils;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * @Description: 默认工厂
 * @Author: 陈世流
 * @Date: 2026/11/26 16:14
 */
@Service
@RequiredArgsConstructor
public class DefaultArmoryFactory {

    private final RootNode rootNode;

    /**
     * @Description: 策略处理器
     * @Author: 陈世流
     * @Date: 2026/11/26 16:15
     */
    public StrategyHandler<ArmoryCommandEntity, DynamicContext, AiAgentRegisterVO> armoryStrategyHandler() {
        return rootNode;
    }

    /**
     * @Description: 动态上下文
     * @Author: 陈世流
     * @Date: 2026/11/26 16:15
     */
    @Data
    @NoArgsConstructor
    @Builder
    @AllArgsConstructor
    public static class DynamicContext implements Context {
        /**
         * OpenAiApi
         */
        private OpenAiApi openAiApi;
        /**
         * OpenAiChatModel
         */
        private ChatModel chatModel;
        /**
         * 智能体集合
         * key：智能体名称
         * value：智能体实例 详情请看 {@link BaseAgent} 的子类
         */
        private final Map<String, BaseAgent> agentGroups = new HashMap<>();
        /**
         * 智能体工作流集合
         */
        private List<AiAgentConfigTableVO.Module.AgentWorkflow> agentWorkflows;
        /**
         * 共享数据
         */
        private final Map<String, Object> data = new HashMap<>();
        /**
         * 顺序执行的智能体 暂时把这个当做最后一个节点 后续再优化
         *
         */
        private SequentialAgent sequentialAgent;

        /**
         * 写入共享数据。
         *
         * @param key   数据标识(约定全局唯一,避免节点间覆盖冲突)
         * @param value 数据值(可为任意类型)
         */
        @Override
        public <T> void setValue(String key, T value) {
            data.put(key, value);
        }

        /**
         * 读取共享数据。
         *
         * @param key 数据标识
         * @return key 对应的数据;不存在时返回 null
         */
        @Override
        @SuppressWarnings("unchecked")
        public <T> T getValue(String key) {
            return (T) data.get(key);
        }

        /**
         * 根据智能体名称列表查询智能体列表。
         *
         * @param agentNames
         * @return
         */
        public List<BaseAgent> queryAgentList(List<String> agentNames) {
            if (CollectionUtils.isEmpty(agentNames) || MapUtils.isEmpty(agentGroups)) {
                return Collections.emptyList();
            }
            return agentNames.stream()
                    .map(agentGroups::get)
                    .filter(Objects::nonNull)
                    .toList();
        }
    }
}
