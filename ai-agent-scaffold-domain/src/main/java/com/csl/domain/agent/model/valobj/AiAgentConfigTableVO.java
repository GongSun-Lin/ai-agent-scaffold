package com.csl.domain.agent.model.valobj;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * @Author 陈世流
 * @Date 2026/11/26 09:13
 * @Description: 智能体配置表 值对象
 */
@Data
public class AiAgentConfigTableVO {
    /**
     * 应用名称
     */
    private String appName;

    /**
     * 智能体基础配置
     */
    private Agent agent;

    /**
     * 模块配置
     */
    private Module module;

    /**
     * 智能体
     */
    @Data
    public static class Agent {
        /**
         * 智能体 ID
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

    /**
     * 智能体模块配置
     */
    @Data
    public static class Module {
        /**
         * AI API配置
         */
        private AiApi aiApi;
        /**
         * 模型配置
         */
        private ChatModel chatModel;
        /**
         * 智能体列表
         */
        private List<Agent> agents;
        /**
         * 智能体工作流列表
         */
        private List<AgentWorkflow> agentWorkflows;

        /**
         * AI API 配置 参考：{@link org.springframework.ai.openai.api.OpenAiApi}
         */
        @Data
        public static class AiApi {
            /**
             * 基础地址
             */
            private String baseUrl;
            /**
             * API 密钥
             */
            private String apiKey;
            /**
             * 对话路径
             */
            private String completionsPath = "/v1/chat/completions";
            /**
             * 向量路径
             */
            private String embeddingsPath = "/v1/embeddings";
        }

        /**
         * 模型配置
         */
        @Data
        public static class ChatModel{
            /**
             * 模型名称
             */
            private String modelName;

            /**
             * 工具MCP配置列表
             */
            private List<ToolMcp> toolMcpList;

            /**
             * 工具MCP配置
             */
            @Data
            public static class ToolMcp {
                private SSEServerParameters sse;
                private StdioServerParameters stdio;

                /**
                 * SSE服务器参数
                 */
                @Data
                public static class SSEServerParameters {
                    /**
                     * 名称
                     */
                    private String name;
                    /**
                     * 基础URI
                     */
                    private String baseUri;
                    /**
                     * SSE端点
                     */
                    private String sseEndpoint;
                    /**
                     * API 密钥 用于认证
                     * <p>非必填项有些 MCP 服务不需要认证</p>
                     */
                    private String apiKey;
                    /**
                     * 请求超时时间
                     */
                    private Integer requestTimeout = 3000;
                }

                /**
                 * Stdio服务器参数 本地 jar 包、工具或 python 编写等调用
                 */
                @Data
                public static class StdioServerParameters {
                    /**
                     * 名称
                     */
                    private String name;
                    /**
                     * 请求超时时间
                     */
                    private Integer requestTimeout = 3000;
                    /**
                     * 服务器参数
                     */
                    private ServerParameters serverParameters;

                    @Data
                    public static class ServerParameters {
                        /**
                         * 命令
                         */
                        private String command;
                        /**
                         * 参数列表
                         */
                        private List<String> args;
                        /**
                         * 环境变量
                         */
                        private Map<String, String> env;

                    }
                }

            }
        }

        /**
         * 智能体配置 (谷歌 ADK) 参考：{@link com.google.adk.agents.LlmAgent}
         */
        @Data
        public static class Agent {
            /**
             * 名称
             */
            private String name;
            /**
             * 指令 系统提示词
             */
            private String instruction;
            /**
             * 描述
             */
            private String description;
            /**
             * 输出键
             */
            private String outputKey;
        }

        /**
         * 智能体工作流 参考：{@link com.google.adk.agents.BaseAgent} 的子类
         */
        @Data
        public static class AgentWorkflow {
            /**
             * 类型；loop、parallel、sequential
             */
            private String type;
            /**
             * 名称
             */
            private String name;
            /**
             * 子智能体列表
             */
            private List<String> subAgents;
            /**
             * 描述
             */
            private String description;
            /**
             * 最大迭代次数 仅 loop 类型有效
             */
            private Integer maxIterations = 3;
        }

    }
}
