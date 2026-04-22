package com.intelligence.mcp.controller;

import com.intelligence.mcp.service.McpServerManagerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/mcps/servers")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class McpServerController {
    private final McpServerManagerService mcpServerManager;

    @PostMapping("/{mcpId}/start")
    public ResponseEntity<Map<String, String>> startMcpServer(@PathVariable String mcpId) {
        mcpServerManager.startMcpServer(mcpId);
        return ResponseEntity.ok(Map.of("status", "starting", "mcpId", mcpId));
    }

    @PostMapping("/{mcpId}/stop")
    public ResponseEntity<Map<String, String>> stopMcpServer(@PathVariable String mcpId) {
        mcpServerManager.stopMcpServer(mcpId);
        return ResponseEntity.ok(Map.of("status", "stopped", "mcpId", mcpId));
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Boolean>> getStatus() {
        return ResponseEntity.ok(mcpServerManager.getMcpServerStatus());
    }

    @GetMapping("/{mcpId}/status")
    public ResponseEntity<Map<String, Object>> getMcpServerStatus(@PathVariable String mcpId) {
        boolean running = mcpServerManager.isMcpServerRunning(mcpId);
        int port = mcpServerManager.getMcpPort(mcpId);
        return ResponseEntity.ok(Map.of(
            "running", running,
            "port", port,
            "endpointUrl", "http://localhost:" + port + "/mcp"
        ));
    }
}