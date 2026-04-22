package com.intelligence.mcp.controller;

import com.intelligence.mcp.dto.AgentRequest;
import com.intelligence.mcp.dto.AgentResponse;
import com.intelligence.mcp.service.McpCatalogService;
import com.intelligence.mcp.service.McpAgentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/mcp/agent")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class McpAgentController {
    private final McpAgentService mcpAgentService;
    private final McpCatalogService mcpCatalogService;

    @PostMapping("/chat")
    public ResponseEntity<AgentResponse> chat(@RequestBody AgentRequest request) {
        AgentResponse response = mcpAgentService.chat(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/capabilities")
    public ResponseEntity<Map<String, Object>> capabilities() {
        return ResponseEntity.ok(Map.of(
                "module", "mcp",
                "displayName", "MCP Management Agent",
                "contractVersion", "1.0",
                "integrationReady", true,
                "agentChatSupported", true,
                "agentChatUrl", "/api/mcp/agent/chat",
                "requiredContract", Map.of(
                        "requestFields", List.of("sessionId", "message", "context"),
                        "responseFields", List.of("sessionId", "status", "message", "result", "question"),
                        "supportedStatuses", List.of("COMPLETED", "NEED_INPUT", "FAILED")
                ),
                "features", List.of(
                        Map.of(
                                "name", "listMcps",
                                "description", "MCP 목록 조회",
                                "method", "GET",
                                "url", "/api/mcps"
                        ),
                        Map.of(
                                "name", "listApis",
                                "description", "API 목록 조회",
                                "method", "GET",
                                "url", "/api/apis"
                        ),
                        Map.of(
                                "name", "catalog",
                                "description", "MCP 카탈로그 조회",
                                "method", "GET",
                                "url", "/api/mcps/catalog"
                        ),
                        Map.of(
                                "name", "serverStatus",
                                "description", "MCP 서버 상태 조회",
                                "method", "GET",
                                "url", "/api/mcps/servers/status"
                        ),
                        Map.of(
                                "name", "startServer",
                                "description", "MCP 서버 시작",
                                "method", "POST",
                                "url", "/api/mcps/servers/{mcpId}/start"
                        ),
                        Map.of(
                                "name", "stopServer",
                                "description", "MCP 서버 중지",
                                "method", "POST",
                                "url", "/api/mcps/servers/{mcpId}/stop"
                        )
                ),
                "catalogSize", mcpCatalogService.getCatalog().size(),
                "missingRequirements", List.of()
        ));
    }
}
