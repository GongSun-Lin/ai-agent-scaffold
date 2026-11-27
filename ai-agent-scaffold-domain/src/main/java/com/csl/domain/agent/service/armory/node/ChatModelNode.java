package com.csl.domain.agent.service.armory.node;

import com.csl.domain.agent.model.entity.ArmoryCommandEntity;
import com.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import com.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import com.csl.domain.agent.service.armory.AbstractArmorySupport;
import com.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import com.csl.wrench3.design.framework.tree.StrategyHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.stereotype.Service;

import java.net.URL;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * @Author 陈世流
 * @Date 2026/11/27 13:41
 * @Description: 会话模型节点
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatModelNode extends AbstractArmorySupport {
    private static final String DEFAULT_ENDPOINT = "/mcp";
    private final AgentNode agentNode;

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
        // 获取上个节点流转的 OpenAiApi 配置
        OpenAiApi openAiApi = dynamicContext.getOpenAiApi();
        // 获取配置信息
        AiAgentConfigTableVO aiAgentConfigTableVO = requestParameter.getAiAgentConfigTableVO();
        // 获取会话模型配置
        AiAgentConfigTableVO.Module.ChatModel chatModelConfig = aiAgentConfigTableVO.getModule().getChatModel();

        // 构建 MCP 客户端
        List<McpSyncClient> mcpSyncClients = new ArrayList<>();
        List<AiAgentConfigTableVO.Module.ChatModel.ToolMcp> toolMcpList = chatModelConfig.getToolMcpList();
        if (CollectionUtils.isNotEmpty(toolMcpList)) {
            for (AiAgentConfigTableVO.Module.ChatModel.ToolMcp toolMcp : toolMcpList) {
                mcpSyncClients.add(createMcpSyncClient(toolMcp));
            }
        }

        // 创建会话模型
        ChatModel chatModel = OpenAiChatModel.builder()
                .openAiApi(openAiApi)
                .defaultOptions(OpenAiChatOptions.builder()
                        .model(chatModelConfig.getModelName())
                        .toolCallbacks(SyncMcpToolCallbackProvider.builder()
                                .mcpClients(mcpSyncClients).build()
                                .getToolCallbacks())
                        .build())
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

    /**
     * @param toolMcp
     * @return io.modelcontextprotocol.client.McpSyncClient
     * @Description: 创建 MCP 同步客户端 一次构建一个 MCP 客户端
     * @Author: 陈世流
     * @Date: 2026/11/27 13:45
     */
    private McpSyncClient createMcpSyncClient(AiAgentConfigTableVO.Module.ChatModel.ToolMcp toolMcp) throws Exception {
        AiAgentConfigTableVO.Module.ChatModel.ToolMcp.SSEServerParameters sseConfig = toolMcp.getSse();
        AiAgentConfigTableVO.Module.ChatModel.ToolMcp.StdioServerParameters stdioConfig = toolMcp.getStdio();

        // 构建 SSE MCP 客户端
        if (null != sseConfig) {
            // 示例地址
            // http://appbuilder.baidu.com/v2/ai_search/mcp?api_key=xxxx
            // 基础地址：http://appbuilder.baidu.com
            // SSE 端点：/v2/ai_search/mcp

            // 原始地址
            String originalBaseUri = sseConfig.getBaseUri();
            // 基础地址 默认使用原始地址
            String baseUri = originalBaseUri;
            // SSE 端点
            String sseEndpoint = sseConfig.getSseEndpoint();
            // 请求超时时间
            Integer requestTimeout = sseConfig.getRequestTimeout();

            // 说明没有配置sseEndpoint，可能把完整的地址写到基础地址中，需要进行截取
            if (StringUtils.isBlank(sseEndpoint)) {
                URL url = new URL(originalBaseUri);

                // 请求协议 http 或 https
                String protocol = url.getProtocol();
                // 主机名
                String host = url.getHost();
                // 端口号
                int port = url.getPort();

                // 拼接基础地址
                baseUri = port == -1 ? protocol + "://" + host : protocol + "://" + host + ":" + port;

                // 截取 SSE 端点
                int index = originalBaseUri.indexOf(baseUri);
                if (index != -1) {
                    sseEndpoint = originalBaseUri.substring(index + baseUri.length());
                }
            }


            // 如果上面截取后仍为空 sseEndpoint 为空，默认使用 /mcp 路径
            sseEndpoint = StringUtils.isBlank(sseEndpoint) ? DEFAULT_ENDPOINT : sseEndpoint;

            // 构建 MCP 请求传输层
            HttpClientStreamableHttpTransport sseClientTransport;
            String mcpApiKey = sseConfig.getApiKey();
            // 如果没有配置 API 密钥，默认使用基础地址
            if (StringUtils.isBlank(mcpApiKey)) {
                sseClientTransport = HttpClientStreamableHttpTransport.builder(baseUri)
                        .endpoint(sseEndpoint)
                        .build();
            } else {
                sseClientTransport = HttpClientStreamableHttpTransport.builder(baseUri)
                        .endpoint(sseEndpoint)
                        .requestBuilder(HttpRequest.newBuilder().header("Authorization", "Bearer " + sseConfig.getApiKey()))
                        .build();
            }

            // 创建 MCP 客户端
            McpSyncClient mcpSyncClient = McpClient
                    .sync(sseClientTransport)
                    .requestTimeout(Duration.ofMillis(requestTimeout.longValue()))
                    .initializationTimeout(Duration.ofSeconds(60))
                    .build();
            // 初始化 MCP 客户端
            McpSchema.InitializeResult initialize = mcpSyncClient.initialize();
            log.info("工具 MCP SSE 初始化 [{}] {}", sseConfig.getName(), initialize);
            // 构建 SSE MCP 客户端
            return mcpSyncClient;
        }

        // 构建 STDIO MCP 客户端
        if (null != stdioConfig) {
            AiAgentConfigTableVO.Module.ChatModel.ToolMcp.StdioServerParameters.ServerParameters serverParameters = stdioConfig.getServerParameters();

            // 构建 STDIO MCP 参数
            ServerParameters stdioParams = ServerParameters.builder(serverParameters.getCommand())
                    .args(serverParameters.getArgs())
                    .env(serverParameters.getEnv())
                    .build();

            // 创建 STDIO 客户端传输层
            StdioClientTransport stdioClientTransport = new StdioClientTransport(stdioParams, new JacksonMcpJsonMapper(new ObjectMapper()));
            // 构建 STDIO MCP 客户端
            McpSyncClient mcpSyncClient = McpClient.sync(stdioClientTransport)
                    .requestTimeout(Duration.ofSeconds(stdioConfig.getRequestTimeout()))
                    .initializationTimeout(Duration.ofSeconds(60))
                    .build();
            // 初始化 MCP 客户端
            McpSchema.InitializeResult initialize = mcpSyncClient.initialize();
            log.info("工具 MCP STDIO 初始化 [{}] {}", stdioConfig.getName(), initialize);
            // 构建 STDIO MCP 客户端
            return mcpSyncClient;
        }

        throw new RuntimeException("工具 MCP SSE 和 STDIO 为空!");
    }
}
