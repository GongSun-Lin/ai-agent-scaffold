package com.csl.domain.agent.service.armory.matter.patch;

import org.apache.commons.collections4.CollectionUtils;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.ToolCallback;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * 带工具执行能力的 ChatModel 包装器。
 *
 * <p>Spring AI 2.1.0 起移除了 {@code internalToolExecutionEnabled} 与各 ChatModel 的内部工具循环，
 * {@link ChatModel#call(Prompt)} 只会返回 function call，不再自动执行工具。
 * 这里通过 ChatClient 内置的 ToolCallingAdvisor 恢复“模型 → 执行工具 → 再问模型”的循环，
 * 仅用于 {@code ToolExecutionMode.SPRING_AI}；ADK 模式下工具由 LlmAgent 执行，不应包装。</p>
 *
 * <p>工具只作为 ChatClient 的 defaultToolCallbacks 注入一次：ChatClient 组装请求时会以
 * {@code ChatModel.getOptions()} 为基础再合并 Prompt 的 options，若两端都带同一批工具，
 * toolCallbacks 会被合并两次，OpenAI 兼容接口会返回 400: Tool names must be unique。</p>
 */
public class ToolExecutingChatModel implements ChatModel {

    private final ChatModel delegate;
    private final ChatClient chatClient;

    public ToolExecutingChatModel(ChatModel delegate, List<ToolCallback> toolCallbacks) {
        this.delegate = delegate;
        ChatClient.Builder builder = ChatClient.builder(delegate);
        if (CollectionUtils.isNotEmpty(toolCallbacks)) {
            builder.defaultTools(toolCallbacks);
        }
        this.chatClient = builder.build();
    }

    @Override
    public @Nullable ChatResponse call(@NonNull Prompt prompt) {
        return chatClient.prompt(prompt).call().chatResponse();
    }

    @Override
    public @NonNull Flux<ChatResponse> stream(@NonNull Prompt prompt) {
        return chatClient.prompt(prompt).stream().chatResponse();
    }

    @Override
    public @NonNull ChatOptions getOptions() {
        return delegate.getOptions();
    }
}
