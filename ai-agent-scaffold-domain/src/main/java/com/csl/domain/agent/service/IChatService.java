package com.csl.domain.agent.service;

import com.csl.domain.agent.model.entity.ChatCommandEntity;
import com.csl.domain.agent.model.valobj.AgentStreamEvent;
import com.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import com.google.adk.events.Event;
import io.reactivex.rxjava3.core.Flowable;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * 对话接口
 */
public interface IChatService {

    /**
     * 创建会话
     *
     * @param agentId
     * @param userId
     * @return
     */
    String createSession(String agentId, String userId);

    /**
     * 处理消息
     *
     * @param chatCommandEntity
     * @return
     */
    List<String> handleMessage(ChatCommandEntity chatCommandEntity);

    /**
     * 处理消息流
     *
     * @param chatCommandEntity
     * @return
     */
    Flowable<AgentStreamEvent> handleMessageStream(ChatCommandEntity chatCommandEntity);
}
