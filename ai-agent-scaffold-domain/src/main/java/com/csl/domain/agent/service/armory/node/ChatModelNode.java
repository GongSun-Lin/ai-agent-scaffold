package com.csl.domain.agent.service.armory.node;

import com.csl.domain.agent.model.entity.ArmoryCommandEntity;
import com.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import com.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import com.csl.domain.agent.model.valobj.enums.McpApiKeyLocation;
import com.csl.domain.agent.service.armory.AbstractArmorySupport;
import com.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import com.csl.types.exception.AgentException;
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
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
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
    private static final String DEFAULT_AUTHORIZATION_HEADER = "Authorization";
    private static final String DEFAULT_API_KEY_QUERY_PARAM = "api_key";
    private static final String DEFAULT_API_KEY_PREFIX = "Bearer ";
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
            // https://appbuilder.baidu.com/v2/ai_search/mcp
            // 基础地址：https://appbuilder.baidu.com
            // 端点：/v2/ai_search/mcp
            // 密钥鉴权位置：header（默认，Authorization: Bearer xxx）或 query（api-key-query-param 指定参数名）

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
            HttpClientStreamableHttpTransport sseClientTransport = buildStreamableHttpTransport(sseConfig, baseUri, sseEndpoint);

            // 创建 MCP 客户端
            McpSyncClient mcpSyncClient = McpClient
                    .sync(sseClientTransport)
                    .requestTimeout(Duration.ofMillis(requestTimeout.longValue()))
                    .initializationTimeout(Duration.ofSeconds(60))
                    .build();
            // 初始化 MCP 客户端
            try {
                McpSchema.InitializeResult initialize = mcpSyncClient.initialize();
                log.info("工具 MCP SSE 初始化 [{}] {}", sseConfig.getName(), initialize);
            } catch (Exception e) {
                log.error("工具 MCP SSE 初始化失败 [{}]，基础地址：{}，端点：{}，鉴权位置：{}",
                        sseConfig.getName(), baseUri, sseEndpoint, sseConfig.getApiKeyLocation(), e);
                throw new AgentException(String.format("工具 MCP [%s] 初始化失败：%s", sseConfig.getName(), rootCauseMessage(e)), e);
            }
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

    /**
     * 构建 Streamable HTTP 传输层，并按配置将 API 密钥放入请求头或查询参数。
     *
     * @param sseConfig   MCP 服务配置
     * @param baseUri     基础地址
     * @param sseEndpoint 端点
     * @return io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport
     * @Description: 适配 API 密钥位于 header 或 query 的两种鉴权方式
     * @Author: 陈世流
     * @Date: 2026/11/28 16:30
     */
    private HttpClientStreamableHttpTransport buildStreamableHttpTransport(AiAgentConfigTableVO.Module.ChatModel.ToolMcp.SSEServerParameters sseConfig,
                                                                           String baseUri, String sseEndpoint) {
        String apiKey = sseConfig.getApiKey();
        // 没有配置 API 密钥，直接使用原始端点
        if (StringUtils.isBlank(apiKey)) {
            return HttpClientStreamableHttpTransport.builder(baseUri)
                    .endpoint(sseEndpoint)
                    .build();
        }

        // 默认将密钥放入请求头，与历史行为保持一致
        McpApiKeyLocation apiKeyLocation = sseConfig.getApiKeyLocation() == null
                ? McpApiKeyLocation.HEADER : sseConfig.getApiKeyLocation();

        return switch (apiKeyLocation) {
            case HEADER -> {
                String headerName = StringUtils.defaultIfBlank(sseConfig.getAuthorizationHeaderName(), DEFAULT_AUTHORIZATION_HEADER);
                String prefix = sseConfig.getApiKeyPrefix() == null ? DEFAULT_API_KEY_PREFIX : sseConfig.getApiKeyPrefix();
                yield HttpClientStreamableHttpTransport.builder(baseUri)
                        .endpoint(sseEndpoint)
                        .requestBuilder(HttpRequest.newBuilder().header(headerName, prefix + apiKey))
                        .build();
            }
            case QUERY -> {
                String queryParam = StringUtils.defaultIfBlank(sseConfig.getApiKeyQueryParam(), DEFAULT_API_KEY_QUERY_PARAM);
                // query 模式的密钥默认不加前缀
                String prefix = sseConfig.getApiKeyPrefix() == null ? "" : sseConfig.getApiKeyPrefix();
                yield HttpClientStreamableHttpTransport.builder(baseUri)
                        .endpoint(appendQueryParameter(sseEndpoint, queryParam, prefix + apiKey))
                        .build();
            }
        };
    }

    /**
     * 将查询参数追加到端点中；若端点已存在同名参数则替换其值。
     *
     * <p>例如：端点 {@code /v2/ai_search/mcp/sse?api_key=} 追加后为
     * {@code /v2/ai_search/mcp/sse?api_key=xxx}。</p>
     *
     * @param endpoint   原始端点
     * @param paramName  参数名
     * @param paramValue 参数值（会进行 URL 编码）
     * @return 带查询参数的端点
     */
    private static String appendQueryParameter(String endpoint, String paramName, String paramValue) {
        String encodedValue = URLEncoder.encode(paramValue, StandardCharsets.UTF_8);

        int queryIndex = endpoint.indexOf('?');
        if (queryIndex < 0) {
            return endpoint + "?" + paramName + "=" + encodedValue;
        }

        String path = endpoint.substring(0, queryIndex);
        StringBuilder query = new StringBuilder();
        boolean replaced = false;
        for (String pair : endpoint.substring(queryIndex + 1).split("&", -1)) {
            if (pair.isEmpty()) {
                continue;
            }
            if (!query.isEmpty()) {
                query.append('&');
            }
            int equalIndex = pair.indexOf('=');
            String name = equalIndex < 0 ? pair : pair.substring(0, equalIndex);
            if (!replaced && paramName.equals(name)) {
                query.append(paramName).append('=').append(encodedValue);
                replaced = true;
            } else {
                query.append(pair);
            }
        }

        if (!replaced) {
            if (!query.isEmpty()) {
                query.append('&');
            }
            query.append(paramName).append('=').append(encodedValue);
        }
        return path + "?" + query;
    }

    /**
     * 获取异常链中最底层的原因描述，便于定位 MCP 初始化失败的具体原因。
     */
    private static String rootCauseMessage(Throwable throwable) {
        Throwable cause = throwable;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return StringUtils.defaultIfBlank(cause.getMessage(), cause.getClass().getSimpleName());
    }
}
