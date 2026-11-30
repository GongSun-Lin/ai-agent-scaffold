package com.csl.domain.agent.service.armory.matter.patch;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.adk.models.BaseLlm;
import com.google.adk.models.BaseLlmConnection;
import com.google.adk.models.LlmRequest;
import com.google.adk.models.LlmResponse;
import com.google.adk.tools.BaseTool;
import com.google.genai.types.Blob;
import com.google.genai.types.Content;
import com.google.genai.types.FileData;
import com.google.genai.types.FunctionCall;
import com.google.genai.types.FunctionDeclaration;
import com.google.genai.types.FunctionResponse;
import com.google.genai.types.Part;
import com.google.genai.types.Schema;
import io.reactivex.rxjava3.core.Flowable;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.util.MimeType;
import org.springframework.util.MimeTypeUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * ADK {@link BaseLlm} 的 Spring AI 适配器（ADK 执行工具模式）。
 *
 * <p>官方 {@code google-adk-spring-ai} 的 {@code SpringAI} 适配器存在两个限制，导致 ADK
 * 的工具回调（如 {@code beforeToolCallback}）不会触发：
 * <ol>
 *     <li>没有关闭 Spring AI 的内部工具执行（{@code internalToolExecutionEnabled} 默认 true），
 *     模型返回的 function call 会被 Spring AI 直接执行并循环，ADK 看不到工具调用；</li>
 *     <li>把 ADK 的 {@code functionResponse} 转回 Spring AI 消息时会直接丢弃，ADK 执行完工具后
 *     无法把结果回传给模型。</li>
 * </ol>
 *
 * <p>本适配器关闭 Spring AI 内部工具执行，让工具调用回到 ADK 的流程（从而触发
 * {@code beforeToolCallback}/{@code afterToolCallback}），并完整支持 functionResponse 到
 * Spring AI {@link ToolResponseMessage} 的转换。
 *
 * <p>仅在配置 {@code toolExecutionMode = ADK} 时使用；默认仍使用官方
 * {@code SpringAI} 适配器，保持原有能力。
 *
 * @Author 陈世流
 * @Date 2026/11/28 18:45
 */
public class SpringAiLlm extends BaseLlm {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final ChatModel chatModel;

    public SpringAiLlm(ChatModel chatModel) {
        super("spring-ai");
        this.chatModel = chatModel;
    }

    @Override
    public Flowable<LlmResponse> generateContent(LlmRequest llmRequest, boolean stream) {
        return Flowable.fromCallable(() -> {
            Prompt prompt = toPrompt(llmRequest);
            ChatResponse chatResponse = chatModel.call(prompt);
            return toLlmResponse(chatResponse);
        });
    }

    @Override
    public BaseLlmConnection connect(LlmRequest llmRequest) {
        throw new UnsupportedOperationException("SpringAiLlm 暂不支持实时（live）连接");
    }

    /**
     * 将 ADK 的 LlmRequest 转换为 Spring AI 的 Prompt。
     *
     * <p>关键点：必须把 {@code functionResponse} 转成 {@link ToolResponseMessage}，
     * 否则模型看不到工具执行结果。
     */
    private Prompt toPrompt(LlmRequest llmRequest) {
        List<Message> messages = new ArrayList<>();

        // 系统提示词
        String systemInstruction = String.join("\n\n", llmRequest.getSystemInstructions());
        if (StringUtils.hasText(systemInstruction)) {
            messages.add(new SystemMessage(systemInstruction));
        }

        // 历史消息
        for (Content content : llmRequest.contents()) {
            String role = content.role().orElse("user");
            List<Part> parts = content.parts().orElse(List.of());
            if ("model".equalsIgnoreCase(role) || "assistant".equalsIgnoreCase(role)) {
                messages.add(toAssistantMessage(parts));
            } else {
                messages.addAll(toUserMessages(parts));
            }
        }

        return new Prompt(messages, toChatOptions(llmRequest));
    }

    /**
     * 转换 user 消息，functionResponse 会被转换为 {@link ToolResponseMessage}，
     * inlineData/fileData（图片、文件等）会被转换为 Spring AI {@link Media}。
     */
    private List<Message> toUserMessages(List<Part> parts) {
        List<Message> messages = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        List<Media> mediaList = new ArrayList<>();
        List<ToolResponseMessage.ToolResponse> toolResponses = new ArrayList<>();

        for (Part part : parts) {
            if (part.text().isPresent()) {
                text.append(part.text().get());
            } else if (part.functionResponse().isPresent()) {
                FunctionResponse functionResponse = part.functionResponse().get();
                toolResponses.add(new ToolResponseMessage.ToolResponse(
                        functionResponse.id().orElse(""),
                        functionResponse.name().orElse(""),
                        toJson(functionResponse.response().orElse(Map.of()))));
            } else if (part.inlineData().isPresent()) {
                // 内联数据（如 base64 图片字节），必须转换为 Media，否则多模态内容会丢失
                part.inlineData().flatMap(this::toMedia).ifPresent(mediaList::add);
            } else if (part.fileData().isPresent()) {
                // 文件 URI（如 gs://、https://），同样转换为 Media
                part.fileData().flatMap(this::toMedia).ifPresent(mediaList::add);
            }
        }

        if (!text.isEmpty() || !mediaList.isEmpty()) {
            UserMessage.Builder builder = UserMessage.builder();
            if (!text.isEmpty()) {
                builder.text(text.toString());
            }
            if (!mediaList.isEmpty()) {
                builder.media(mediaList);
            }
            messages.add(builder.build());
        }
        if (!toolResponses.isEmpty()) {
            // 工具结果必须单独作为 patch 消息返回，且要带上对应的 tool_call_id
            messages.add(ToolResponseMessage.builder().responses(toolResponses).build());
        }
        return messages;
    }

    /**
     * ADK 内联数据 -> Spring AI Media（支持 byte[] 图片等）。
     */
    private Optional<Media> toMedia(Blob blob) {
        return blob.data().map(bytes -> Media.builder()
                .mimeType(resolveMimeType(blob.mimeType().orElse(null)))
                .data(bytes)
                .build());
    }

    /**
     * ADK 文件 URI -> Spring AI Media（传字符串 URL，由 Spring AI 按远程图片/文件处理）。
     */
    private Optional<Media> toMedia(FileData fileData) {
        return fileData.fileUri().map(fileUri -> Media.builder()
                .mimeType(resolveMimeType(fileData.mimeType().orElse(null)))
                .data(fileUri)
                .build());
    }

    private MimeType resolveMimeType(String mimeType) {
        if (!StringUtils.hasText(mimeType)) {
            return MimeType.valueOf(MimeTypeUtils.APPLICATION_OCTET_STREAM_VALUE);
        }
        return MimeType.valueOf(mimeType);
    }

    /**
     * 转换 model 消息，functionCall 会被转换为 {@link AssistantMessage.ToolCall}。
     */
    private AssistantMessage toAssistantMessage(List<Part> parts) {
        StringBuilder text = new StringBuilder();
        List<AssistantMessage.ToolCall> toolCalls = new ArrayList<>();

        for (Part part : parts) {
            if (part.text().isPresent()) {
                text.append(part.text().get());
            } else if (part.functionCall().isPresent()) {
                FunctionCall functionCall = part.functionCall().get();
                String id = functionCall.id().orElseGet(() -> "call_" + UUID.randomUUID());
                toolCalls.add(new AssistantMessage.ToolCall(
                        id,
                        "function",
                        functionCall.name().orElse(""),
                        toJson(functionCall.args().orElse(Map.of()))));
            }
        }

        if (toolCalls.isEmpty()) {
            return new AssistantMessage(text.toString());
        }
        return AssistantMessage.builder()
                .content(text.toString())
                .toolCalls(toolCalls)
                .build();
    }

    /**
     * 构造 Spring AI 请求选项。
     *
     * <p>必须显式关闭 Spring AI 的内部工具执行，让 ADK 负责执行工具。
     */
    private ChatOptions toChatOptions(LlmRequest llmRequest) {
        ToolCallingChatOptions.Builder builder = ToolCallingChatOptions.builder()
                .internalToolExecutionEnabled(false);

        List<ToolCallback> toolCallbacks = toToolCallbacks(llmRequest.tools());
        if (!toolCallbacks.isEmpty()) {
            builder.toolCallbacks(toolCallbacks);
        }

        llmRequest.config().ifPresent(config -> {
            config.temperature().ifPresent(value -> builder.temperature(value.doubleValue()));
            config.maxOutputTokens().ifPresent(builder::maxTokens);
            config.topP().ifPresent(value -> builder.topP(value.doubleValue()));
            config.topK().ifPresent(value -> builder.topK(value.intValue()));
            config.stopSequences()
                    .filter(sequences -> !sequences.isEmpty())
                    .ifPresent(builder::stopSequences);
        });

        return builder.build();
    }

    /**
     * 把 ADK 的工具声明转换为 Spring AI 的 ToolCallback。
     *
     * <p>因为关闭了内部执行，这里的 callback 只会被用于向模型声明工具，不会真正执行；
     * 真正的执行由 ADK 调用 {@link BaseTool#runAsync} 完成。
     */
    private List<ToolCallback> toToolCallbacks(Map<String, BaseTool> tools) {
        List<ToolCallback> callbacks = new ArrayList<>();
        if (tools == null || tools.isEmpty()) {
            return callbacks;
        }

        for (BaseTool tool : tools.values()) {
            // 由 Spring AI ToolCallback 适配而来的工具，直接复用原始定义，避免 schema 信息损失
            if (tool instanceof SpringAiTool springAiTool) {
                callbacks.add(springAiTool.toolCallback());
                continue;
            }

            FunctionDeclaration declaration = tool.declaration().orElse(null);
            if (declaration == null) {
                continue;
            }

            Function<Map<String, Object>, String> function = args ->
                    toJson(tool.runAsync(args, null).blockingGet());

            FunctionToolCallback.Builder<Map<String, Object>, String> callbackBuilder =
                    FunctionToolCallback.builder(tool.name(), function)
                            .description(tool.description());

            declaration.parameters().ifPresent(parameters -> {
                callbackBuilder.inputType(Map.class);
                callbackBuilder.inputSchema(toJson(toSpringAiSchema(parameters)));
            });

            callbacks.add(callbackBuilder.build());
        }
        return callbacks;
    }

    /**
     * ADK Schema -> Spring AI 可接受的 JSON Schema Map。
     */
    private Map<String, Object> toSpringAiSchema(Schema schema) {
        Map<String, Object> json = new LinkedHashMap<>();
        schema.type().ifPresent(type -> json.put("type", type.knownEnum().name().toLowerCase()));
        schema.description().ifPresent(description -> json.put("description", description));

        schema.properties().ifPresent(properties -> {
            Map<String, Object> propertyJson = new LinkedHashMap<>();
            properties.forEach((name, value) -> propertyJson.put(name, toSpringAiSchema(value)));
            json.put("properties", propertyJson);
        });

        schema.required().ifPresent(required -> json.put("required", required));
        schema.items().ifPresent(items -> json.put("items", toSpringAiSchema(items)));
        schema.enum_().ifPresent(values -> json.put("enum", values));
        return json;
    }

    /**
     * Spring AI ChatResponse -> ADK LlmResponse，保留 function call 的 id，供工具执行与结果回传使用。
     */
    private LlmResponse toLlmResponse(ChatResponse chatResponse) {
        if (chatResponse == null || chatResponse.getResults().isEmpty()) {
            return LlmResponse.builder().build();
        }

        Generation generation = chatResponse.getResult();
        AssistantMessage assistantMessage = generation.getOutput();

        List<Part> parts = new ArrayList<>();
        if (StringUtils.hasText(assistantMessage.getText())) {
            parts.add(Part.fromText(assistantMessage.getText()));
        }

        for (AssistantMessage.ToolCall toolCall : assistantMessage.getToolCalls()) {
            if (!"function".equals(toolCall.type())) {
                continue;
            }
            FunctionCall functionCall = FunctionCall.builder()
                    .id(toolCall.id())
                    .name(toolCall.name())
                    .args(parseJson(toolCall.arguments()))
                    .build();
            parts.add(Part.builder().functionCall(functionCall).build());
        }

        Content content = Content.builder()
                .role("model")
                .parts(parts)
                .build();

        return LlmResponse.builder()
                .content(content)
                .turnComplete(true)
                .build();
    }

    private Map<String, Object> parseJson(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return OBJECT_MAPPER.readValue(json, MAP_TYPE);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private String toJson(Object value) {
        try {
            return OBJECT_MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("JSON 序列化失败", e);
        }
    }
}
