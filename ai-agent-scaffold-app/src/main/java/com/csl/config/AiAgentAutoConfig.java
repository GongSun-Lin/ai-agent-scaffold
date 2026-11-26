package com.csl.config;

import com.csl.domain.agent.model.valobj.properties.AiAgentAutoConfigProperties;
import com.csl.types.exception.BusinessException;
import com.csl.types.utils.GsonUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;

/**
 * @Author 陈世流
 * @Date 2026/11/26 09:49
 * @Description: AI Agent自动配置
 */
@Component
@Slf4j
@EnableConfigurationProperties(AiAgentAutoConfigProperties.class)
@RequiredArgsConstructor
public class AiAgentAutoConfig implements ApplicationListener<ApplicationEvent> {
    private final AiAgentAutoConfigProperties properties;


    /**
     * Handle an application event.
     *
     * @param event the event to respond to
     */
    @Override
    public void onApplicationEvent(ApplicationEvent event) {
        try {
            log.info("Ai Agent 智能体装配 {}", GsonUtils.toJson(properties.getTables().values()));
        } catch (Exception e) {
            throw new BusinessException("AI Agent 智能体装配失败", e);
        }
    }

}
