package com.csl.api.dto.response.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 创建会话响应
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@Schema(description = "创建会话响应")
public class CreateSessionResponse {
    /**
     * 会话 ID
     */
    @Schema(description = "会话 ID")
    private String sessionId;

}
