package com.csl.domain.agent.service.chat.converter;

import com.csl.domain.agent.model.valobj.AgentStreamEvent;
import com.csl.domain.agent.model.valobj.enums.AgentEventType;
import com.csl.types.utils.GsonUtils;
import com.google.adk.events.Event;
import com.google.genai.types.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * ADK Event -> 领域流式事件。
 */
public final class AgentStreamEventConverter {

    private AgentStreamEventConverter() {
    }

    public static List<AgentStreamEvent> convert(Event event) {
        if (event == null) {
            return List.of();
        }

        // 错误事件优先
        if (event.errorCode().isPresent() || event.errorMessage().isPresent()) {
            return List.of(AgentStreamEvent.builder()
                    .id(event.id())
                    .author(event.author())
                    .type(AgentEventType.ERROR)
                    .timestamp(event.timestamp())
                    .errorCode(event.errorCode().map(FinishReason::toString).orElse(null))
                    .errorMessage(event.errorMessage().orElse(null))
                    .build());
        }

        List<Part> parts = event.content()
                .flatMap(Content::parts)
                .orElse(List.of());

        List<AgentStreamEvent> events = new ArrayList<>(parts.size());

        for (Part part : parts) {
            AgentEventType type = AgentEventType.typeOf(part);
            if (type == AgentEventType.EMPTY) {
                continue;
            }

            AgentStreamEvent.AgentStreamEventBuilder builder = AgentStreamEvent.builder()
                    .id(event.id())
                    .author(event.author())
                    .type(type)
                    .timestamp(event.timestamp())
                    .partial(event.partial().orElse(false))
                    .turnComplete(event.turnComplete().orElse(false))
                    .finalResponse(event.finalResponse());

            switch (type) {
                // 回答 || 思考内容
                case TEXT, THOUGHT ->
                        builder.text(part.text().orElse(""));
                // 工具调用
                case TOOL_CALL -> {
                    FunctionCall call = part.functionCall().get();
                    builder.toolCallId(call.id().orElse(null))
                            .toolName(call.name().orElse(""))
                            .toolArgs(call.args().orElse(Map.of()));
                }
                // 工具调用响应
                case TOOL_RESPONSE -> {
                    FunctionResponse response = part.functionResponse().get();
                    builder.toolCallId(response.id().orElse(null))
                            .toolName(response.name().orElse(""));
                    // 不要把 response.response() 放进领域事件，里面可能是整段搜索结果
                }
                // 图片/文件
                case MULTIMODAL -> part.inlineData()
                        .flatMap(Blob::mimeType)
                        .or(() -> part.fileData().flatMap(FileData::mimeType))
                        .ifPresent(builder::mimeType);

                default -> {
                    // CODE / ERROR / DONE / EMPTY
                }
            }

            events.add(builder.build());
        }

        // 没有可下发的 part，但本轮结束：发一个 DONE，前端才能收尾
        if (events.isEmpty() && event.turnComplete().orElse(false)) {
            events.add(AgentStreamEvent.builder()
                    .id(event.id())
                    .author(event.author())
                    .type(AgentEventType.DONE)
                    .timestamp(event.timestamp())
                    .turnComplete(true)
                    .finalResponse(event.finalResponse())
                    .build());
        }
        return events;
    }
}
