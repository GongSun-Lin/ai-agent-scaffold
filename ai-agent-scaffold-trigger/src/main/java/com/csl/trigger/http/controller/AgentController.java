package com.csl.trigger.http.controller;

import com.csl.api.IAgentAPI;
import com.csl.api.dto.request.agent.AiAgentConfigResponse;
import com.csl.api.dto.request.agent.ChatRequest;
import com.csl.api.dto.request.agent.CreateSessionRequest;
import com.csl.api.dto.response.agent.ChatResponse;
import com.csl.api.dto.response.agent.CreateSessionResponse;
import com.csl.api.response.BaseResponse;
import com.csl.api.response.ResultUtils;
import com.csl.domain.agent.model.entity.ChatCommandEntity;
import com.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import com.csl.domain.agent.model.valobj.enums.AgentEventType;
import com.csl.domain.agent.service.IAgentService;
import com.csl.domain.agent.service.IChatService;
import com.csl.trigger.http.converter.AgentApiConverter;
import com.google.adk.events.Event;
import com.google.genai.types.*;
import io.reactivex.rxjava3.core.Flowable;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.*;

/**
 * @Author 陈世流
 * @Date 2026/11/30 15:31
 * @Description: 智能体控制层
 */
@RestController
@RequestMapping("/agent/v1")
@Slf4j
@RequiredArgsConstructor
@Tag(name = "AgentController", description = "智能体管理相关接口")
public class AgentController implements IAgentAPI {
    private final IAgentService agentService;
    private final IChatService chatService;
    private final AgentApiConverter agentApiConverter;

    /**
     * 查询智能体配置列表
     *
     * @return
     */
    @GetMapping(value = "query_ai_agent_config_list")
    @Override
    @Operation(summary = "查询智能体配置列表", description = "查询智能体配置列表接口")
    public BaseResponse<List<AiAgentConfigResponse>> queryAiAgentConfigList() {
        List<AiAgentConfigTableVO.Agent> agents = agentService.queryAiAgentConfigList();
        return ResultUtils.success(agentApiConverter.toAiAgentConfigResponseList(agents));
    }

    /**
     * 创建会话
     *
     * @param createSessionRequest
     * @return
     */
    @Override
    @PostMapping(value = "create_session")
    @Operation(summary = "创建会话", description = "创建会话接口")
    public BaseResponse<CreateSessionResponse> createSession(@RequestBody CreateSessionRequest createSessionRequest) {
        log.info("创建会话 agentId:{} userId:{}", createSessionRequest.getAgentId(), createSessionRequest.getUserId());
        String session = chatService.createSession(createSessionRequest.getAgentId(), createSessionRequest.getUserId());
        return ResultUtils.success(agentApiConverter.toCreateSessionResponse(session));
    }

    /**
     * 对话请求
     *
     * @param chatRequest
     * @return
     */
    @Override
    @PostMapping(value = "chat")
    @Operation(summary = "对话请求", description = "对话请求接口")
    public BaseResponse<ChatResponse> chat(@RequestBody ChatRequest chatRequest) {
        log.info("智能体对话流 agentId:{} userId:{},message:{},sessionId:{}", chatRequest.getAgentId(), chatRequest.getUserId(), chatRequest.getMessage(), chatRequest.getSessionId());
        ChatCommandEntity chatCommand = agentApiConverter.toChatCommand(chatRequest);
        List<String> contents = chatService.handleMessage(chatCommand);
        return ResultUtils.success(agentApiConverter.toChatResponse(contents));
    }

    /**
     * 流式对话请求
     *
     * @param chatRequest
     * @return
     */
    @Override
    @PostMapping(value = "chat_stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "流式对话请求", description = "流式对话请求接口")
    public SseEmitter chatStream(@RequestBody ChatRequest chatRequest) {
        log.info("智能体对话流 agentId:{} userId:{},message:{},sessionId:{}",
                chatRequest.getAgentId(), chatRequest.getUserId(),

                chatRequest.getMessage(), chatRequest.getSessionId());
        SseEmitter emitter = new SseEmitter(3 * 60 * 1000L);
        ChatCommandEntity chatCommand = agentApiConverter.toChatCommand(chatRequest);

        chatService.handleMessageStream(chatCommand)
                .subscribe(event -> {
                    try {
                        emitter.send(SseEmitter.event()
                                .name(toSseEventName(event.getType()))
                                .id(event.getId())
                                .data(event));
                    } catch (Exception e) {
                        log.error("流式对话发送失败", e);
                        emitter.completeWithError(e);
                    }
                }, emitter::completeWithError, emitter::complete);
        return emitter;
    }

    private String toSseEventName(AgentEventType type) {
        return switch (type) {
            case TEXT -> "message";
            case THOUGHT -> "thought";
            case TOOL_CALL -> "tool_call";
            case TOOL_RESPONSE -> "tool_response";
            case MULTIMODAL -> "multimodal";
            case CODE -> "code";
            case ERROR -> "error";
            case DONE -> "done";
            case EMPTY -> "empty";
        };
    }
}
