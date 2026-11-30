package com.csl.api;


import com.csl.api.dto.request.agent.AiAgentConfigResponse;
import com.csl.api.dto.request.agent.ChatRequest;
import com.csl.api.dto.request.agent.CreateSessionRequest;
import com.csl.api.dto.response.agent.ChatResponse;
import com.csl.api.dto.response.agent.CreateSessionResponse;
import com.csl.api.response.BaseResponse;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;

import java.util.List;

/**
 * @Author 陈世流
 * @Date 2026/8/22 22:36
 * @Description: 智能体服务接口
 */
public interface IAgentAPI {
    /**
     * 查询智能体配置列表
     * @return
     */
    BaseResponse<List<AiAgentConfigResponse>> queryAiAgentConfigList();

    /**
     * 创建会话
     * @param createSessionRequest
     * @return
     */
    BaseResponse<CreateSessionResponse> createSession(CreateSessionRequest createSessionRequest);
    /**
     * 对话请求
     * @param chatRequest
     * @return
     */
    BaseResponse<ChatResponse> chat(ChatRequest chatRequest);
    /**
     * 流式对话请求
     * @param chatRequest
     * @return
     */
    ResponseBodyEmitter chatStream(ChatRequest chatRequest);
}
