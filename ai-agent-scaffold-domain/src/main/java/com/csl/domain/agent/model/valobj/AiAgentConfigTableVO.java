package com.csl.domain.agent.model.valobj;

import com.csl.domain.agent.model.valobj.enums.McpApiKeyLocation;
import com.csl.domain.agent.model.valobj.enums.ToolExecutionMode;
import com.csl.domain.agent.model.valobj.enums.ToolSkillsType;
import com.csl.domain.agent.service.armory.matter.plugin.MyTestPlugin;
import com.google.adk.tools.BaseTool;
import com.google.adk.tools.ToolContext;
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
         * 运行器配置
         */
        private Runner runner;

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
        public static class ChatModel {
            /**
             * 模型名称
             */
            private String modelName;

            /**
             * 工具MCP配置列表
             */
            private List<ToolMcp> toolMcpList;

            /**
             * 工具 skills 配置列表
             */
            private List<ToolSkills> toolSkillsList;

            /**
             * 工具执行方式
             * <p>默认 {@link ToolExecutionMode#SPRING_AI}，保持原有能力：
             * 工具配置在 ChatModel 上由 Spring AI 执行。无法 {@link com.google.adk.runner.Runner} 的插件功能的工具回调。
             * 测试请见{@link MyTestPlugin#beforeToolCallback(BaseTool, Map, ToolContext)}
             * </p>
             * <p>配置为 {@link ToolExecutionMode#ADK} 时，工具会适配成 ADK BaseTool
             * 注册到 LlmAgent，由 ADK 执行，可触发插件功能回调。</p>
             */
            private ToolExecutionMode toolExecutionMode = ToolExecutionMode.SPRING_AI;

            /**
             * 工具MCP配置
             */
            @Data
            public static class ToolMcp {
                private SSEServerParameters sse;
                private StdioServerParameters stdio;
                private LocalServerParameters local;

                /**
                 * 调用该 MCP 服务提供的工具时，需要忽略的工具参数名。
                 *
                 * <p>部分 MCP 服务会声明一些可选参数，但当前账号/应用没有对应权限，
                 * 而大模型可能会自动填充这些参数，导致服务端返回鉴权类错误。
                 * 配置后会在大模型返回的工具参数中剔除这些字段。
                 * 例如百度搜索 MCP 有个 model 参数可选，作用是把搜索的结果给模型进行二次总结。
                 * 参数明明是可选的，可是你这里调用的大模型却把这个参数设置上去了，但是这个大模型在百度开放平台不存在或者你的帐号没有这个模型权限
                 * 然后却调用了这个大模型救护导致报错。当前这个 ignoredParameters 属性就用来忽略一些可选的参数，仅在你调用 MCP 出现异常时使用
                 * 否则无需关注。
                 * </p>
                 */
                private List<String> ignoredParameters;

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
                     * 鉴权信息的位置：header / query，默认 header
                     */
                    private McpApiKeyLocation apiKeyLocation = McpApiKeyLocation.HEADER;
                    /**
                     * 鉴权位置为 query 时使用的查询参数名，默认 api_key
                     * <p>例如百度地图为 ak</p>
                     */
                    private String apiKeyQueryParam = "api_key";
                    /**
                     * 鉴权前缀
                     * <p>为 null 时按位置取默认值：header 模式为 "Bearer "，query 模式无前缀</p>
                     * <p>配置为空串表示不加任何前缀</p>
                     */
                    private String apiKeyPrefix;
                    /**
                     * 鉴权请求头部名称 只有请求方式为 header 时有效
                     */
                    private String authorizationHeaderName = "Authorization";
                    /**
                     * 请求超时时间
                     */
                    private Integer requestTimeout = 3000;
                }

                /**
                 * Stdio服务器参数 支持 Node / JS 包、本地 jar、Python命令、Go/Rust/C++ 等语言编写好的可执行文件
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

                /**
                 * 本地工具参数
                 */
                @Data
                public static class LocalServerParameters {
                    /**
                     * 工具服务 Bean 名称
                     */
                    private String name;
                }

            }

            /**
             * 工具 skills 配置
             */
            @Data
            public static class ToolSkills {
                /**
                 * 类型: directory、resource
                 */
                private ToolSkillsType type = ToolSkillsType.DIRECTORY;
                /**
                 * 路径
                 */
                private String path;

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

        /**
         * 运行器配置 指定运行哪个智能体
         */
        @Data
        public static class Runner {
            /**
             * 运行的智能体名称
             */
            private String agentName;
            /**
             * 插件名称列表
             */
            private List<String> pluginNameList;
        }
    }
}
