package com.csl.domain.agent.service.armory.matter.patch;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

/**
 * 带工具执行能力的 ChatModel 包装器。
 *
 * <p>Spring AI 2.1.0 起移除了 {@code internalToolExecutionEnabled} 与各 ChatModel 的内部工具循环，
 * {@link ChatModel#call(Prompt)} 只会返回 function call，不再自动执行工具。
 * 这里通过 ChatClient 内置的 ToolCallingAdvisor 恢复“模型 → 执行工具 → 再问模型”的循环，
 * 仅用于 {@code ToolExecutionMode.SPRING_AI}；ADK 模式下工具由 LlmAgent 执行，不应包装。</p>
 */
public class ToolExecutingChatModel implements ChatModel {

    private final ChatModel delegate;
    private final ChatClient chatClient;

    public ToolExecutingChatModel(ChatModel delegate) {
        this.delegate = delegate;
        this.chatClient = ChatClient.create(delegate);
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
