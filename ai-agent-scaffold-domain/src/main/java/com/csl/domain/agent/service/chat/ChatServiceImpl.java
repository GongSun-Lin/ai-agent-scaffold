package com.csl.domain.agent.service.chat;

import com.csl.domain.agent.model.entity.ChatCommandEntity;
import com.csl.domain.agent.model.valobj.AgentStreamEvent;
import com.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import com.csl.domain.agent.model.valobj.enums.AgentEventType;
import com.csl.domain.agent.service.IChatService;
import com.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import com.csl.domain.agent.service.chat.converter.AgentStreamEventConverter;
import com.csl.types.enums.common.ResponseCode;
import com.csl.types.exception.AgentException;
import com.google.adk.agents.RunConfig;
import com.google.adk.events.Event;
import com.google.adk.runner.InMemoryRunner;
import com.google.genai.types.*;
import io.reactivex.rxjava3.core.Flowable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @Author 陈世流
 * @Date 2026/11/30 11:23
 * @Description: 对话服务实现类
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ChatServiceImpl implements IChatService {
    private final DefaultArmoryFactory defaultArmoryFactory;
    /**
     * 基于内存的用户会话映射
     */
    private final Map<String, String> userSessions = new ConcurrentHashMap<>();
    /**
     * 模型角色
     */
    private static final String MODEL_ROLE = "model";
    /**
     * 用户角色
     */
    private static final String USER_ROLE = "user";

    /**
     * 创建会话
     *
     * @param agentId
     * @param userId
     * @return
     */
    @Override
    public String createSession(String agentId, String userId) {
        // 参数校验
        if (StringUtils.isAnyBlank(agentId, userId)) {
            throw new AgentException(ResponseCode.PARAMS_ERROR, "agentID 或 userID 为空!");
        }
        // 获取智能体注册信息
        AiAgentRegisterVO aiAgentRegisterVO = getAiAgentRegisterVO(agentId);

        String appName = aiAgentRegisterVO.getAppName();
        InMemoryRunner runner = aiAgentRegisterVO.getRunner();
        String sessionKey = buildSessionKey(agentId, userId);
        // 创建会话并返回会话ID
        return userSessions.computeIfAbsent(sessionKey, key -> runner.sessionService()
                .createSession(appName, userId)
                .blockingGet()
                .id());
    }

    private String buildSessionKey(String agentId, String userId) {
        return agentId + ":" + userId;
    }

    /**
     * 处理消息
     *
     * @param chatCommandEntity
     * @return
     */
    @Override
    public List<String> handleMessage(ChatCommandEntity chatCommandEntity) {
        List<String> outputs = new ArrayList<>();
        // 阻塞收集流式结果
        runChat(chatCommandEntity, RunConfig.builder()
                .streamingMode(RunConfig.StreamingMode.NONE)
                .build())
                .flatMapIterable(AgentStreamEventConverter::convert)
                .filter(event -> event.getType() == AgentEventType.TEXT)
                .map(AgentStreamEvent::getText)
                .filter(StringUtils::isNotBlank)
                .blockingForEach(outputs::add);
        // 返回结果
        return outputs;
    }

    /**
     * 处理消息流
     *
     * @param chatCommandEntity
     * @return
     */
    @Override
    public Flowable<AgentStreamEvent> handleMessageStream(ChatCommandEntity chatCommandEntity) {
        return runChat(chatCommandEntity, RunConfig.builder()
                .streamingMode(RunConfig.StreamingMode.SSE)
                .build())
                .flatMapIterable(AgentStreamEventConverter::convert)
                .doOnError(e -> log.error("流式对话失败", e));
    }

    // 私有辅助方法

    /**
     * 获取智能体注册信息，不存在时抛出异常
     *
     * @param agentId
     * @return
     */
    private AiAgentRegisterVO getAiAgentRegisterVO(String agentId) {
        AiAgentRegisterVO aiAgentRegisterVO = defaultArmoryFactory.getAiAgentRegisterVO(agentId);
        // 检查智能体注册信息是否为空
        if (null == aiAgentRegisterVO) {
            throw new AgentException(ResponseCode.E0001);
        }
        return aiAgentRegisterVO;
    }

    /**
     * 执行对话，返回事件流（流式/非流式共用同一套前置逻辑）
     *
     * @param chatCommandEntity
     * @return
     */
    private Flowable<Event> runChat(ChatCommandEntity chatCommandEntity, RunConfig runConfig) {
        if (null == chatCommandEntity) {
            throw new AgentException(ResponseCode.PARAMS_ERROR, "参数不能为空!");
        }
        String agentId = chatCommandEntity.getAgentId();
        // 获取智能体注册信息
        AiAgentRegisterVO aiAgentRegisterVO = getAiAgentRegisterVO(agentId);

        String userId = chatCommandEntity.getUserId();
        String sessionId = chatCommandEntity.getSessionId();
        // 判断会话 ID 是否为空，如果为空则创建会话
        if (StringUtils.isBlank(sessionId)) {
            sessionId = createSession(agentId, userId);
        }

        // 创建内容对象
        Content content = Content.builder()
                .role(USER_ROLE)
                .parts(buildParts(chatCommandEntity))
                .build();

        // 获取运行器并执行
        InMemoryRunner runner = aiAgentRegisterVO.getRunner();
        return runner.runAsync(userId, sessionId, content, runConfig);
    }

    /**
     * 构建用户消息内容
     *
     * @param chatCommandEntity
     * @return
     */
    private List<Part> buildParts(ChatCommandEntity chatCommandEntity) {
        // 创建消息列表
        List<Part> parts = new ArrayList<>();
        // 添加文本消息
        List<ChatCommandEntity.Content.Text> texts = chatCommandEntity.getTexts();
        if (CollectionUtils.isNotEmpty(texts)) {
            for (ChatCommandEntity.Content.Text text : texts) {
                if (StringUtils.isNotBlank(text.getMessage())) {
                    parts.add(Part.fromText(text.getMessage()));
                }
            }
        }
        // 添加文件消息
        List<ChatCommandEntity.Content.File> files = chatCommandEntity.getFiles();
        if (CollectionUtils.isNotEmpty(files)) {
            for (ChatCommandEntity.Content.File file : files) {
                if (StringUtils.isNotBlank(file.getFileUri())) {
                    parts.add(Part.fromUri(file.getFileUri(), file.getMimeType()));
                }
            }
        }
        // 添加内联数据消息
        List<ChatCommandEntity.Content.InlineData> inlineDatas = chatCommandEntity.getInlineDatas();
        if (CollectionUtils.isNotEmpty(inlineDatas)) {
            for (ChatCommandEntity.Content.InlineData inlineData : inlineDatas) {
                if (ArrayUtils.isNotEmpty(inlineData.getBytes())) {
                    parts.add(Part.fromBytes(inlineData.getBytes(), inlineData.getMimeType()));
                }
            }
        }
        // 返回消息列表
        return parts;
    }
}
