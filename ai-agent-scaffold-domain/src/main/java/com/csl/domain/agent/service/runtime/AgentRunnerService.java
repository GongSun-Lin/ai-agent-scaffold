package com.csl.domain.agent.service.runtime;

import com.csl.domain.agent.model.entity.ArmoryCommandEntity;
import com.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import com.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import com.csl.types.exception.AgentException;
import com.google.adk.runner.InMemoryRunner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 按会话创建/缓存智能体运行时。
 *
 * <p>Agent 级模板仍由启动时的装配链生成（MCP/skills 等共享工具只建一次）；
 * 每个会话通过本服务重建一次 LlmAgent + InMemoryRunner，使本地工具按
 * userId/sessionId 使用独立的工作区和记忆目录。单用户场景下 userId/sessionId
 * 固定，行为与共享运行时一致。</p>
 *
 * @Author 陈世流
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentRunnerService {

    /**
     * 空闲运行时保留时长；超过后可被清理（会话本身也是内存态）
     */
    private static final long IDLE_TTL_MILLIS = Duration.ofHours(12).toMillis();

    /**
     * 运行时缓存上限，超过后触发空闲清理
     */
    private static final int MAX_RUNNERS = 2000;

    private final DefaultArmoryFactory defaultArmoryFactory;

    private final Map<String, RunnerHolder> runners = new ConcurrentHashMap<>();

    /**
     * 创建并缓存会话级运行时。
     *
     * @param agentId   智能体 ID
     * @param userId    用户 ID
     * @param sessionId 会话 ID（由调用方预先生成，便于确定工作目录）
     * @return 会话级 runner
     */
    public InMemoryRunner createRunner(String agentId, String userId, String sessionId) {
        String key = key(agentId, userId, sessionId);
        RunnerHolder existing = runners.get(key);
        if (existing != null) {
            existing.touch();
            return existing.runner();
        }

        AiAgentRegisterVO template = defaultArmoryFactory.getAiAgentRegisterVO(agentId);
        if (template == null) {
            throw new AgentException("智能体不存在: " + agentId);
        }
        if (template.getConfig() == null) {
            throw new AgentException("智能体运行时配置缺失，请重新装配: " + agentId);
        }

        // 复用模板的 ChatModel / OpenAIClient / 共享工具，只重建与作用域相关的部分
        DefaultArmoryFactory.DynamicContext dynamicContext = new DefaultArmoryFactory.DynamicContext();
        dynamicContext.setOpenAiClient(template.getOpenAiClient());
        dynamicContext.setChatModel(template.getChatModel());
        dynamicContext.setSharedToolCallbacks(template.getSharedToolCallbacks());
        dynamicContext.setUserId(userId);
        dynamicContext.setSessionId(sessionId);
        dynamicContext.setSessionScoped(true);

        try {
            AiAgentRegisterVO built = defaultArmoryFactory.armoryStrategyHandler().apply(
                    ArmoryCommandEntity.builder()
                            .aiAgentConfigTableVO(template.getConfig())
                            .build(),
                    dynamicContext);

            RunnerHolder holder = new RunnerHolder(built.getRunner());
            RunnerHolder previous = runners.putIfAbsent(key, holder);
            evictIdleIfNeeded();
            log.info("按会话创建运行时: agentId={}, userId={}, sessionId={}", agentId, userId, sessionId);
            return previous != null ? previous.runner() : holder.runner();
        } catch (AgentException e) {
            throw e;
        } catch (Exception e) {
            throw new AgentException("创建会话运行时失败: " + agentId + "/" + userId + "/" + sessionId, e);
        }
    }

    /**
     * 获取已创建的会话级运行时；不存在时说明会话已过期。
     */
    public InMemoryRunner getRunner(String agentId, String userId, String sessionId) {
        RunnerHolder holder = runners.get(key(agentId, userId, sessionId));
        if (holder == null) {
            throw new AgentException("会话不存在或已过期，请重新创建会话");
        }
        holder.touch();
        return holder.runner();
    }

    private static String key(String agentId, String userId, String sessionId) {
        return agentId + "|" + userId + "|" + sessionId;
    }

    private void evictIdleIfNeeded() {
        if (runners.size() < MAX_RUNNERS) {
            return;
        }
        long cutoff = System.currentTimeMillis() - IDLE_TTL_MILLIS;
        int before = runners.size();
        runners.entrySet().removeIf(entry -> entry.getValue().lastAccess() < cutoff);
        log.warn("会话运行时数量达到上限 {}，清理空闲实例 {} 个，当前 {} 个",
                MAX_RUNNERS, before - runners.size(), runners.size());
    }

    /**
     * 运行时包装：记录最后访问时间，供空闲清理使用。
     */
    private static final class RunnerHolder {

        private final InMemoryRunner runner;

        private final AtomicLong lastAccess = new AtomicLong(System.currentTimeMillis());

        private RunnerHolder(InMemoryRunner runner) {
            this.runner = runner;
        }

        private InMemoryRunner runner() {
            return runner;
        }

        private void touch() {
            lastAccess.set(System.currentTimeMillis());
        }

        private long lastAccess() {
            return lastAccess.get();
        }
    }
}
