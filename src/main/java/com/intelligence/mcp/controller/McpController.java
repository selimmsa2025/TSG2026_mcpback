package com.intelligence.mcp.controller;

import com.intelligence.mcp.dto.*;
import com.intelligence.mcp.service.McpService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/mcps")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class McpController {
    private final McpService mcpService;

    @GetMapping
    public ResponseEntity<List<McpResponse>> getAllMcp() {
        return ResponseEntity.ok(mcpService.getAllMcp());
    }

    @GetMapping("/{name}")
    public ResponseEntity<McpResponse> getMcpByName(@PathVariable String name) {
        return ResponseEntity.ok(mcpService.getMcpByName(name));
    }

    @PostMapping
    public ResponseEntity<McpResponse> createMcp(@RequestBody McpRequest request) {
        return ResponseEntity.ok(mcpService.createMcp(request));
    }

    @PutMapping("/{name}")
    public ResponseEntity<McpResponse> updateMcp(
            @PathVariable String name,
            @RequestBody McpRequest request) {
        return ResponseEntity.ok(mcpService.updateMcp(name, request));
    }

    @DeleteMapping("/{name}")
    public ResponseEntity<Void> deleteMcp(@PathVariable String name) {
        mcpService.deleteMcp(name);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request) {
        String response = mcpService.chat(request);
        return ResponseEntity.ok(ChatResponse.builder()
                .response(response)
                .build());
    }
}