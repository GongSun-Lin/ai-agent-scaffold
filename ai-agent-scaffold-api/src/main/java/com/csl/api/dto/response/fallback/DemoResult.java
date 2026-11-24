package com.csl.api.dto.response.fallback;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 降级演示结果。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "降级演示结果")
public class DemoResult {

    @Schema(description = "提示信息")
    private String message;

    @Schema(description = "是否发生降级")
    private boolean degraded;

    @Schema(description = "触发降级的异常类型；正常调用时为空")
    private String exceptionType;

    @Schema(description = "当前熔断器状态：CLOSED / OPEN / HALF_OPEN / FORCED_OPEN 等")
    private String circuitState;

    @Schema(description = "方法体实际执行次数（熔断打开后不再增长）")
    private int executedCount;
}
