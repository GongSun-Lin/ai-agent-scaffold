package com.csl.trigger.http.controller;

import com.csl.api.dto.response.fallback.CircuitStatus;
import com.csl.api.dto.response.fallback.DemoResult;
import com.csl.trigger.http.fallback.FallbackDemoConstants;
import com.csl.trigger.http.fallback.FallbackService;
import com.csl.api.response.BaseResponse;
import com.csl.types.enums.common.ResponseCode;
import com.csl.types.exception.BusinessException;
import com.csl.api.response.ResultUtils;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 降级与熔断演示。
 *
 * <p>演示两个独立的熔断器实例：</p>
 * <ul>
 *   <li>{@code demoSystem}：抛非业务异常，异常会计入失败率，达到阈值后熔断；</li>
 *   <li>{@code demoBusiness}：抛 {@link BusinessException}，被 {@code ignore-exceptions} 排除，
 *       不计入失败率，因此调用多少次都不会触发熔断。</li>
 * </ul>
 * 实例名称在 application.yml 的 {@code resilience4j.circuitbreaker.instances} 中配置。
 */
@RestController
@RequestMapping("/fallback")
@Slf4j
@RequiredArgsConstructor
@Tag(name = "FallBackDemoController", description = "降级 / 熔断测试相关操作")
public class FallBackDemoController {

    private final FallbackService fallbackService;
    private final CircuitBreakerRegistry circuitBreakerRegistry;

    // ------------------------------------------------------------------
    // 1. 非业务异常：降级 + 熔断
    // ------------------------------------------------------------------

    /**
     * 默认前 5 次成功，第 6 次开始抛出 {@link IllegalStateException}。
     * <p>失败会计入熔断统计；当窗口内调用数达到 {@code minimum-number-of-calls}（10）
     * 且失败率达到 {@code failure-rate-threshold}（50%）时，熔断器打开。</p>
     *
     * @param failAfter 前 N 次调用成功，第 N+1 次开始抛异常；默认 5
     */
    @GetMapping("/system")
    @CircuitBreaker(name = FallbackDemoConstants.SYSTEM_CIRCUIT, fallbackMethod = "systemFallback")
    @Operation(summary = "非业务异常降级 / 熔断演示",
            description = "默认前 5 次成功，第 6 次开始抛 IllegalStateException。"
                    + "异常计入失败率，窗口内调用数达到 minimum-number-of-calls "
                    + "且失败率达到阈值后熔断。")
    public BaseResponse<DemoResult> system(
            @Parameter(description = "前 N 次调用成功，第 N+1 次开始抛非业务异常", example = "5")
            @RequestParam(defaultValue = "5") int failAfter) {
        int call = FallbackDemoConstants.SYSTEM_EXECUTED_COUNT.incrementAndGet();
        if (call > failAfter) {
            throw new IllegalStateException("模拟非业务异常（第 " + call + " 次调用）");
        }
        return ResultUtils.success(DemoResult.builder()
                .message("调用成功（第 " + call + " 次）")
                .degraded(false)
                .circuitState(circuitState(FallbackDemoConstants.SYSTEM_CIRCUIT))
                .executedCount(call)
                .build());
    }

    /**
     * 非业务异常的兜底方法。
     * <p>签名 = 原方法参数 + 一个异常参数（这里用 Throwable，同时覆盖
     * 熔断打开时的 CallNotPermittedException）。</p>
     */
    private BaseResponse<DemoResult> systemFallback(int failAfter, Throwable e) {
        // 业务异常不降级（system 演示不会抛，这里保留通用写法）
        if (e instanceof BusinessException be) {
            throw be;
        }
        DemoResult result = fallbackService.systemFallback(failAfter, e);
        return ResultUtils.error(ResponseCode.FALLBACK_ERROR.getCode(), result,
                ResponseCode.FALLBACK_ERROR.getMessage());
    }

    // ------------------------------------------------------------------
    // 2. 业务异常：ignore-exceptions，不降级、不熔断
    // ------------------------------------------------------------------

    /**
     * 每次调用都抛出 {@link BusinessException}。
     * <p>该异常在 {@code ignore-exceptions} 中，既不计入成功也不计入失败，
     * 因此无论调用多少次，{@code demoBusiness} 都会保持 CLOSED。</p>
     */
    @GetMapping("/business")
    @CircuitBreaker(name = FallbackDemoConstants.BUSINESS_CIRCUIT, fallbackMethod = "businessFallback")
    @Operation(summary = "业务异常不降级演示",
            description = "每次抛出 BusinessException。它在 ignore-exceptions 中，"
                    + "不计入失败率，因此调用多少次都不会熔断；fallback 会把它原样抛出。")
    public BaseResponse<DemoResult> business() {
        int call = FallbackDemoConstants.BUSINESS_EXECUTED_COUNT.incrementAndGet();
        throw new BusinessException(ResponseCode.OPERATION_ERROR, "模拟业务异常（第 " + call + " 次调用）");
    }

    /**
     * 业务异常的兜底方法。
     * <p><b>关键点：</b>Resilience4j 的 fallback 会捕获所有 Throwable，即使
     * {@code ignore-exceptions} 已经把它排除在熔断统计之外。因此这里必须把
     * {@link BusinessException} 重新抛出，交给 {@code GlobalExceptionHandler} 返回业务错误。</p>
     */
    private BaseResponse<DemoResult> businessFallback(Throwable e) {
        if (e instanceof BusinessException be) {
            throw be;
        }
        var cb = circuitBreakerRegistry.circuitBreaker(FallbackDemoConstants.BUSINESS_CIRCUIT);
        log.warn("业务熔断演示：出现非业务异常，执行降级", e);
        DemoResult result = DemoResult.builder()
                .message("非业务异常降级")
                .degraded(true)
                .exceptionType(e.getClass().getSimpleName())
                .circuitState(cb.getState().name())
                .executedCount(FallbackDemoConstants.BUSINESS_EXECUTED_COUNT.get())
                .build();
        return ResultUtils.error(ResponseCode.FALLBACK_ERROR.getCode(), result,
                ResponseCode.FALLBACK_ERROR.getMessage());
    }

    // ------------------------------------------------------------------
    // 3. 状态观察 / 重置 / 手工降级
    // ------------------------------------------------------------------

    /**
     * 查看指定熔断器的状态与统计。
     */
    @GetMapping("/status")
    @Operation(summary = "查看熔断器状态",
            description = "查看指定实例的状态、滑动窗口统计、失败率和熔断阈值")
    public BaseResponse<CircuitStatus> status(
            @Parameter(description = "熔断器实例名", example = FallbackDemoConstants.SYSTEM_CIRCUIT)
            @RequestParam(defaultValue = FallbackDemoConstants.SYSTEM_CIRCUIT) String name) {
        var cb = circuitBreakerRegistry.circuitBreaker(name);
        var metrics = cb.getMetrics();
        var config = cb.getCircuitBreakerConfig();
        return ResultUtils.success(CircuitStatus.builder()
                .name(name)
                .state(cb.getState().name())
                .bufferedCalls(metrics.getNumberOfBufferedCalls())
                .successfulCalls(metrics.getNumberOfSuccessfulCalls())
                .failedCalls(metrics.getNumberOfFailedCalls())
                .notPermittedCalls(metrics.getNumberOfNotPermittedCalls())
                .failureRate(metrics.getFailureRate())
                .slowCallRate(metrics.getSlowCallRate())
                .executedCount(executedCount(name))
                .slidingWindowSize(config.getSlidingWindowSize())
                .minimumNumberOfCalls(config.getMinimumNumberOfCalls())
                .failureRateThreshold(config.getFailureRateThreshold())
                .triggerRule(String.format("窗口内调用数 >= %d 且失败率 >= %.0f%% 时打开",
                        config.getMinimumNumberOfCalls(), config.getFailureRateThreshold()))
                .build());
    }

    /**
     * 重置熔断器：状态恢复 CLOSED 并清空统计。
     *
     * @param name 实例名；{@code all} 表示重置全部实例
     */
    @PostMapping("/reset")
    @Operation(summary = "重置熔断器", description = "恢复 CLOSED 并清空统计；name=all 重置全部实例")
    public BaseResponse<String> reset(
            @Parameter(description = "熔断器实例名，all 表示全部", example = FallbackDemoConstants.SYSTEM_CIRCUIT)
            @RequestParam(defaultValue = FallbackDemoConstants.SYSTEM_CIRCUIT) String name) {
        if ("all".equalsIgnoreCase(name)) {
            circuitBreakerRegistry.getAllCircuitBreakers().forEach(cb -> cb.reset());
            FallbackDemoConstants.SYSTEM_EXECUTED_COUNT.set(0);
            FallbackDemoConstants.BUSINESS_EXECUTED_COUNT.set(0);
            return ResultUtils.success("已重置所有熔断器及演示计数");
        }
        circuitBreakerRegistry.circuitBreaker(name).reset();
        resetExecutedCount(name);
        return ResultUtils.success("已重置熔断器: " + name);
    }

    /**
     * 手工降级：强制打开熔断器，后续请求直接走 fallback，不再执行方法体。
     */
    @PostMapping("/force-open")
    @Operation(summary = "手工降级", description = "强制打开熔断器，后续请求直接走 fallback")
    public BaseResponse<String> forceOpen(
            @Parameter(description = "熔断器实例名", example = FallbackDemoConstants.SYSTEM_CIRCUIT)
            @RequestParam(defaultValue = FallbackDemoConstants.SYSTEM_CIRCUIT) String name) {
        circuitBreakerRegistry.circuitBreaker(name).transitionToForcedOpenState();
        return ResultUtils.success("已强制打开熔断器: " + name + "，后续请求将直接降级");
    }

    // ------------------------------------------------------------------
    // 辅助方法
    // ------------------------------------------------------------------

    private String circuitState(String name) {
        return circuitBreakerRegistry.circuitBreaker(name).getState().name();
    }

    private int executedCount(String name) {
        return switch (name) {
            case FallbackDemoConstants.SYSTEM_CIRCUIT -> FallbackDemoConstants.SYSTEM_EXECUTED_COUNT.get();
            case FallbackDemoConstants.BUSINESS_CIRCUIT -> FallbackDemoConstants.BUSINESS_EXECUTED_COUNT.get();
            default -> -1;
        };
    }

    private void resetExecutedCount(String name) {
        switch (name) {
            case FallbackDemoConstants.SYSTEM_CIRCUIT -> FallbackDemoConstants.SYSTEM_EXECUTED_COUNT.set(0);
            case FallbackDemoConstants.BUSINESS_CIRCUIT -> FallbackDemoConstants.BUSINESS_EXECUTED_COUNT.set(0);
            default -> {
                // 非演示实例，无计数可重置
            }
        }
    }
}
