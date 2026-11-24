package com.csl.trigger.http.fallback;

import lombok.experimental.UtilityClass;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 降级 / 熔断演示常量与计数。
 * <p>演示状态天然是有状态的，集中放在这里，避免 Controller 与降级实现互相静态引用。</p>
 */
@UtilityClass
public final class FallbackDemoConstants {

    /**
     * 非业务异常演示实例：失败会计入熔断统计
     */
    public static final String SYSTEM_CIRCUIT = "demoSystem";

    /**
     * 业务异常演示实例：BusinessException 被 ignore-exceptions 排除
     */
    public static final String BUSINESS_CIRCUIT = "demoBusiness";

    /**
     * 方法体实际执行次数（熔断打开后不再增长）
     */
    public static final AtomicInteger SYSTEM_EXECUTED_COUNT = new AtomicInteger();
    public static final AtomicInteger BUSINESS_EXECUTED_COUNT = new AtomicInteger();

}
