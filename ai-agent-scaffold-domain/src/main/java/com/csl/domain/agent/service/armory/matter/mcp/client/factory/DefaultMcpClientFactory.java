package com.csl.domain.agent.service.armory.matter.mcp.client.factory;


import com.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import com.csl.domain.agent.service.armory.matter.mcp.client.ToolMcpCreateService;
import com.csl.domain.agent.service.armory.matter.mcp.client.impl.LocalToolMcpCreateServiceImpl;
import com.csl.domain.agent.service.armory.matter.mcp.client.impl.SSEToolMcpCreateServiceImpl;
import com.csl.domain.agent.service.armory.matter.mcp.client.impl.StdioToolMcpCreateServiceImpl;
import com.csl.types.enums.common.ResponseCode;
import com.csl.types.exception.AgentException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * @Author 陈世流
 * @Date 2026/11/28 16:56
 * @Description: MCP服务默认工厂
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DefaultMcpClientFactory {
    private final SSEToolMcpCreateServiceImpl sseToolMcpCreateService;
    private final LocalToolMcpCreateServiceImpl localToolMcpCreateService;
    private final StdioToolMcpCreateServiceImpl stdioToolMcpCreateService;

    /**
     * @param toolMcp
     * @return com.csl.domain.agent.service.armory.matter.client.mcp.ToolMcpCreateService
     * @Description: 根据toolMcp类型返回对应的MCP服务
     * @Author: 陈世流
     * @Date: 2026/11/28 16:59
     */
    public ToolMcpCreateService getToolMcpCreateService(AiAgentConfigTableVO.Module.ChatModel.ToolMcp toolMcp) {
        if (null != toolMcp.getSse()) {
            return sseToolMcpCreateService;
        }
        if (null != toolMcp.getLocal()) {
            return localToolMcpCreateService;
        }
        if (null != toolMcp.getStdio()) {
            return stdioToolMcpCreateService;
        }
        throw new AgentException(ResponseCode.NOT_FOUND_ERROR.getCode(), "未找到对应的MCP服务！");
    }
}
