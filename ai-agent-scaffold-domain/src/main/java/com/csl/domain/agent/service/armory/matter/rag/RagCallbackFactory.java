package com.csl.domain.agent.service.armory.matter.rag;

import com.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * RAG 预检索回调工厂。
 *
 * <p>所有 Agent 共享一个按 invocationId 命名的有界 LRU 缓存：
 * 同一个用户问题在一次 invocation 内只检索一次，
 * 模型调用其他工具后再次进入回调时直接复用结果。</p>
 *
 * @Author 陈世流
 */
@Service
@RequiredArgsConstructor
public class RagCallbackFactory {

    /**
     * 缓存容量；超过后淘汰最久未使用的条目
     */
    private static final int CACHE_CAPACITY = 2048;

    private final RagRetriever ragRetriever;
    private final RagVectorStoreResolver vectorStoreResolver;

    private final Map<String, String> retrievalCache = Collections.synchronizedMap(
            new LinkedHashMap<>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                    return size() > CACHE_CAPACITY;
                }
            });

    /**
     * 创建预检索回调。
     *
     * @param rag RAG 配置
     * @return ADK beforeModel 回调
     */
    public RagBeforeModelCallback create(AiAgentConfigTableVO.Module.ChatModel.Rag rag) {
        VectorStore vectorStore = vectorStoreResolver.resolve(rag.getVectorStoreName());
        return new RagBeforeModelCallback(rag, vectorStore, ragRetriever, retrievalCache);
    }
}
