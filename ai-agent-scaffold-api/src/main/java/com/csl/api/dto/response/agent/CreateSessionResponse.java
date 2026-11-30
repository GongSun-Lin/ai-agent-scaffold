package com.csl.api.dto.response.agent;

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
public class CreateSessionResponse {
    /**
     * 会话 ID
     */
    private String sessionId;

}
