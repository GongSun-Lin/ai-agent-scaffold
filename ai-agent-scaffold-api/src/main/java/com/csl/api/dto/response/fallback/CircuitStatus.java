package com.csl.api.dto.response.fallback;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 熔断器状态与统计。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "熔断器状态与统计")
public class CircuitStatus {

    @Schema(description = "熔断器实例名")
    private String name;

    @Schema(description = "当前状态")
    private String state;

    @Schema(description = "滑动窗口内的调用总数")
    private int bufferedCalls;

    @Schema(description = "窗口内的成功调用数")
    private int successfulCalls;

    @Schema(description = "窗口内的失败调用数")
    private int failedCalls;

    @Schema(description = "因熔断打开而被拒绝的调用数")
    private long notPermittedCalls;

    @Schema(description = "失败率（%）；窗口内无调用时可能为 -1")
    private float failureRate;

    @Schema(description = "慢调用比例（%）")
    private float slowCallRate;

    @Schema(description = "方法体实际执行次数")
    private int executedCount;

    @Schema(description = "滑动窗口大小")
    private int slidingWindowSize;

    @Schema(description = "触发熔断所需的最小调用数")
    private int minimumNumberOfCalls;

    @Schema(description = "失败率阈值（%）")
    private float failureRateThreshold;

    @Schema(description = "熔断触发规则说明")
    private String triggerRule;
}
