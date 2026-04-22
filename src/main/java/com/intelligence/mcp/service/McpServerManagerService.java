package com.intelligence.mcp.service;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class McpServerManagerService {

    private final Map<String, Process> mcpProcesses = new ConcurrentHashMap<>();
    private final Map<String, String> mcpCommands = Map.of(
        "excel", "/home/hoons/.local/share/pipx/venvs/uv/bin/uvx excel-mcp-server streamable-http",
        "postgres", "/home/hoons/.local/share/pipx/venvs/uv/bin/uvx postgres-mcp --transport sse --sse-port 8001",
        "filesystem", "/home/hoons/.local/share/pipx/venvs/uv/bin/uvx filesystem-mcp-server",
        "github", "/home/hoons/.local/share/pipx/venvs/uv/bin/uvx github-mcp-server",
        "memory", "/home/hoons/.local/share/pipx/venvs/uv/bin/uvx memory-mcp-server"
    );

    private final Map<String, String> mcpEnv = Map.of(
        "excel", "FASTMCP_PORT=8000",
        "postgres", "DATABASE_URI=postgresql://postgres:selim0516!@192.168.0.211:5432/postgres",
        "filesystem", "FASTMCP_PORT=8002",
        "github", "FASTMCP_PORT=8003",
        "memory", "FASTMCP_PORT=8004"
    );

    private final Map<String, String> mcpWorkDir = Map.of(
        "excel", System.getProperty("user.dir")
    );

    private final Map<String, Integer> mcpPorts = Map.of(
        "excel", 8000,
        "postgres", 8001,
        "filesystem", 8002,
        "github", 8003,
        "memory", 8004
    );

    @PostConstruct
    public void init() {
        log.info("MCP Server Manager initialized");
    }

    public void startMcpServer(String mcpId) {
        if (mcpProcesses.containsKey(mcpId) && mcpProcesses.get(mcpId).isAlive()) {
            log.warn("MCP server {} is already running", mcpId);
            return;
        }

        String command = mcpCommands.get(mcpId);
        if (command == null) {
            log.error("Unknown MCP server: {}", mcpId);
            return;
        }

        int port = mcpPorts.getOrDefault(mcpId, 8000);
        killProcessOnPort(port);

        try {
            ProcessBuilder pb = new ProcessBuilder("sh", "-c", command);
            String envVar = mcpEnv.get(mcpId);
            if (envVar != null) {
                for (String pair : envVar.split("&")) {
                    String[] kv = pair.split("=", 2);
                    if (kv.length == 2) {
                        pb.environment().put(kv[0], kv[1]);
                    }
                }
            }
            String workDir = mcpWorkDir.get(mcpId);
            if (workDir != null) {
                pb.directory(new java.io.File(workDir));
            }
            pb.redirectErrorStream(true);
            Process process = pb.start();
            mcpProcesses.put(mcpId, process);

            new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        log.debug("MCP {}: {}", mcpId, line);
                    }
                } catch (Exception e) {
                    log.error("Error reading MCP server output: {}", mcpId);
                }
            }).start();

            log.info("Started MCP server: {} with command: {}", mcpId, command);
        } catch (Exception e) {
            log.error("Failed to start MCP server: {}", mcpId, e);
        }
    }

    public void stopMcpServer(String mcpId) {
        Process process = mcpProcesses.get(mcpId);
        if (process != null && process.isAlive()) {
            process.destroyForcibly();
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            mcpProcesses.remove(mcpId);
            log.info("Stopped MCP server: {}", mcpId);
        }
    }

    public Map<String, Boolean> getMcpServerStatus() {
        Map<String, Boolean> status = new HashMap<>();
        mcpCommands.keySet().forEach(mcpId -> {
            Process process = mcpProcesses.get(mcpId);
            status.put(mcpId, process != null && process.isAlive());
        });
        return status;
    }

    public boolean isMcpServerRunning(String mcpId) {
        Process process = mcpProcesses.get(mcpId);
        return process != null && process.isAlive();
    }

    public int getMcpPort(String mcpId) {
        return mcpPorts.getOrDefault(mcpId, 8000);
    }

    private void killProcessOnPort(int port) {
        try {
            ProcessBuilder pb = new ProcessBuilder("sh", "-c", "lsof -ti:" + port + " | xargs -r kill -9");
            pb.start();
            Thread.sleep(500);
            log.info("Killed any process on port {}", port);
        } catch (Exception e) {
            log.debug("No process to kill on port {}", port);
        }
    }
}