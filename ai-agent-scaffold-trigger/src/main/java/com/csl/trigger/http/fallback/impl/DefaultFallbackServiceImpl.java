package com.csl.trigger.http.fallback.impl;

import com.csl.api.dto.response.fallback.DemoResult;
import com.csl.trigger.http.fallback.FallbackDemoConstants;
import com.csl.trigger.http.fallback.FallbackService;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 默认降级服务实现。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DefaultFallbackServiceImpl implements FallbackService {

    private final CircuitBreakerRegistry circuitBreakerRegistry;

    @Override
    public DemoResult systemFallback(int failAfter, Throwable e) {
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker(FallbackDemoConstants.SYSTEM_CIRCUIT);
        boolean circuitOpen = cb.getState() == CircuitBreaker.State.OPEN;
        int executed = FallbackDemoConstants.SYSTEM_EXECUTED_COUNT.get();

        log.warn("非业务异常触发降级: state={}, exception={}, executed={}, failed={}, buffered={}",
                cb.getState(), e.getClass().getSimpleName(), executed,
                cb.getMetrics().getNumberOfFailedCalls(),
                cb.getMetrics().getNumberOfBufferedCalls());

        return DemoResult.builder()
                .message(circuitOpen
                        ? "熔断器已打开：方法体未执行，直接返回降级结果"
                        : "非业务异常：方法体已执行（failAfter=" + failAfter + "），返回降级结果")
                .degraded(true)
                .exceptionType(e.getClass().getSimpleName())
                .circuitState(cb.getState().name())
                .executedCount(executed)
                .build();
    }
}
