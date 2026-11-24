package com.csl.trigger.http.fallback;

import com.csl.api.dto.response.fallback.DemoResult;

/**
 * 降级服务。
 * <p>用于演示「fallback 方法位于其他 Bean」的场景。</p>
 */
public interface FallbackService {

    /**
     * 非业务异常的降级处理。
     *
     * @param failAfter 前 N 次调用成功，第 N+1 次开始抛异常
     * @param e         触发降级的异常
     * @return 降级结果
     */
    DemoResult systemFallback(int failAfter, Throwable e);
}
