package com.intelligence.mcp.service;

import com.intelligence.mcp.dto.*;
import com.intelligence.mcp.entity.Mcp;
import com.intelligence.mcp.repository.McpRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class McpService {
    private final McpRepository mcpRepository;
    private final McpServerManagerService mcpServerManagerService;
    private final ApiMasterService apiMasterService;
    private final ExcelGenerationService excelGenerationService;
    private final ChatClient.Builder chatClientBuilder;

    private static final Map<String, String> MCP_SERVER_IDS = Map.of(
        "엑셀", "excel",
        "excel", "excel",
        "포스트그레", "postgres",
        "postgres", "postgres",
        "파일시스템", "filesystem",
        "filesystem", "filesystem",
        "깃허브", "github",
        "github", "github",
        "메모리", "memory",
        "memory", "memory"
    );

    public List<McpResponse> getAllMcp() {
        return mcpRepository.findAll().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    public McpResponse getMcpByName(String name) {
        Mcp mcp = mcpRepository.findByName(name)
                .orElseThrow(() -> new RuntimeException("MCP not found: " + name));
        return toResponse(mcp);
    }

    @Transactional
    public McpResponse createMcp(McpRequest request) {
        if (mcpRepository.existsByName(request.getName())) {
            throw new RuntimeException("MCP already exists: " + request.getName());
        }
        Mcp mcp = Mcp.builder()
                .name(request.getName())
                .endpointUrl(request.getEndpointUrl())
                .status(request.getStatus() != null ? request.getStatus() : "active")
                .build();
        mcp = mcpRepository.save(mcp);
        log.info("Created MCP: {}", mcp.getName());
        return toResponse(mcp);
    }

    @Transactional
    public McpResponse updateMcp(String name, McpRequest request) {
        Mcp mcp = mcpRepository.findByName(name)
                .orElseThrow(() -> new RuntimeException("MCP not found: " + name));
        mcp.setEndpointUrl(request.getEndpointUrl());
        if (request.getStatus() != null) {
            mcp.setStatus(request.getStatus());
        }
        mcp = mcpRepository.save(mcp);
        log.info("Updated MCP: {}", mcp.getName());
        return toResponse(mcp);
    }

    @Transactional
    public void deleteMcp(String name) {
        Mcp mcp = mcpRepository.findByName(name)
                .orElseThrow(() -> new RuntimeException("MCP not found: " + name));
        mcpRepository.delete(mcp);
        log.info("Deleted MCP: {}", name);
    }

    public String chat(ChatRequest request) {
        String message = request.getMessage() != null ? request.getMessage().toLowerCase().trim() : "";
        String originalMessage = request.getMessage() != null ? request.getMessage() : "";

        if (isApiListRequest(message)) {
            return handleListApis();
        }

        if (isExcelRequest(message)) {
            return handleGenerateApiExcel(originalMessage);
        }

        if (isListRequest(message)) {
            return handleListMcps();
        }

        if (isStatusRequest(message)) {
            return handleMcpStatus(originalMessage);
        }

        if (isStartRequest(message)) {
            return handleStartMcp(originalMessage);
        }

        if (isStopRequest(message)) {
            return handleStopMcp(originalMessage);
        }

        return chatWithMcpContext(request);
    }

    private boolean isListRequest(String message) {
        return (message.contains("어떤") || message.contains("무슨") || message.contains("사용") || message.contains("등록된")) &&
               message.contains("mcp") ||
               message.contains("mcp 목록") || message.contains("mcp 리스트") ||
               message.contains("mcp서버 목록") || message.contains("mcpserver list");
    }

    private boolean isStatusRequest(String message) {
        return message.contains("상태") || message.contains("실행") ||
               message.contains("돌아가고") || message.contains("running") ||
               message.contains("status") || message.contains("작동");
    }

    private boolean isStartRequest(String message) {
        return message.contains("시작") || message.contains("켜") ||
               message.contains("실행") && !message.contains("중지") ||
               message.contains("start") || message.contains("launch");
    }

    private boolean isStopRequest(String message) {
        return message.contains("중지") || message.contains("종료") ||
               message.contains("꺼") || message.contains("stop") ||
               message.contains("kill");
    }

    private boolean isApiListRequest(String message) {
        return (message.contains("api") && (message.contains("목록") || message.contains("리스트") || message.contains("조회"))) ||
               message.contains("api 목록") || message.contains("api 리스트") ||
               message.contains("apis") || message.contains("api들") ||
               (message.contains("어떤") && message.contains("api"));
    }

    private boolean isExcelRequest(String message) {
        return (message.contains("엑셀") || message.contains("excel") || message.contains("xlsx")) &&
               (message.contains("생성") || message.contains("만들") || message.contains("다운") || message.contains("export"));
    }

    private String handleListMcps() {
        List<Mcp> mcps = mcpRepository.findAll();
        Map<String, Boolean> serverStatus = mcpServerManagerService.getMcpServerStatus();

        if (mcps.isEmpty()) {
            return "현재 등록된 MCP 서버가 없습니다.\n\n" +
                   "사용 가능한 MCP 서버 목록:\n" +
                   getAvailableMcpList();
        }

        StringBuilder sb = new StringBuilder();
        sb.append("현재 등록된 MCP 서버 목록:\n\n");

        for (Mcp mcp : mcps) {
            boolean running = serverStatus.getOrDefault(mcp.getName(), false);
            String statusEmoji = running ? "🟢" : "⚫";
            String statusText = running ? "실행중" : "정지";
            sb.append(String.format("%s %s (%s)\n", statusEmoji, mcp.getName(), statusText));
            sb.append(String.format("   URL: %s\n\n", mcp.getEndpointUrl()));
        }

        sb.append("\n사용 가능한 전체 MCP 서버:\n");
        sb.append(getAvailableMcpList());

        return sb.toString();
    }

    private String getAvailableMcpList() {
        return "- excel: 엑셀 생성/편집\n" +
               "- postgres: PostgreSQL 데이터베이스\n" +
               "- filesystem: 파일 시스템 접근\n" +
               "- github: GitHub API 연동\n" +
               "- memory: 메모리 기반 저장";
    }

    private String handleListApis() {
        var apis = apiMasterService.getAllApis();

        if (apis.isEmpty()) {
            return "현재 등록된 API가 없습니다.";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("📋 등록된 API 목록 (총 ").append(apis.size()).append("개):\n\n");

        for (var api : apis) {
            String methodEmoji = switch (api.getApiMethod() != null ? api.getApiMethod().toUpperCase() : "") {
                case "GET" -> "🔵 GET";
                case "POST" -> "🟢 POST";
                case "PUT" -> "🟡 PUT";
                case "DELETE" -> "🔴 DELETE";
                case "PATCH" -> "🟠 PATCH";
                default -> "⚪ " + api.getApiMethod();
            };

            sb.append(String.format("%s %s\n", methodEmoji, api.getApiNm()));
            sb.append(String.format("   URL: %s\n", api.getApiUrl()));
            if (api.getApiDesc() != null && !api.getApiDesc().isEmpty()) {
                sb.append(String.format("   설명: %s\n", api.getApiDesc()));
            }
            sb.append(String.format("   API ID: %s\n\n", api.getApiId()));
        }

        sb.append("\n💡 특정 API의 엑셀 문서를 생성하려면:\n");
        sb.append("   '`{API명}` 엑셀 생성해줘' 또는 '`{API ID}` API 엑셀로 만들어줘'");

        return sb.toString();
    }

    private String handleGenerateApiExcel(String originalMessage) {
        var apis = apiMasterService.getAllApis();

        if (apis.isEmpty()) {
            return "현재 등록된 API가 없어서 엑셀을 생성할 수 없습니다.";
        }

        String targetApiId = null;
        String targetApiNm = null;

        originalMessage = originalMessage.toLowerCase();

        for (var api : apis) {
            String apiIdLower = api.getApiId() != null ? api.getApiId().toLowerCase() : "";
            String apiNmLower = api.getApiNm() != null ? api.getApiNm().toLowerCase() : "";

            if (originalMessage.contains(apiIdLower) || originalMessage.contains(apiNmLower)) {
                targetApiId = api.getApiId();
                targetApiNm = api.getApiNm();
                break;
            }
        }

        if (targetApiId == null) {
            return "생성할 API를特定해주세요.\n\n" +
                   "예: '사용자 API 엑셀 생성해줘' 또는 'user-api 엑셀 만들어줘'\n\n" +
                   "사용 가능한 API 목록:\n" + handleListApis();
        }

        try {
            String filePath = excelGenerationService.generateApiSpecExcel(targetApiId);
            return String.format("✅ '%s' API 명세서 엑셀을 생성했습니다.\n\n📁 파일 경로: %s", targetApiNm, filePath);
        } catch (Exception e) {
            log.error("엑셀 생성 실패: {}", targetApiId, e);
            return String.format("❌ '%s' API 명세서 생성에 실패했습니다: %s", targetApiNm, e.getMessage());
        }
    }

    private String handleMcpStatus(String originalMessage) {
        Map<String, Boolean> status = mcpServerManagerService.getMcpServerStatus();

        String targetMcp = extractMcpName(originalMessage);
        if (targetMcp != null) {
            Boolean isRunning = status.get(targetMcp);
            if (isRunning == null) {
                return String.format("'%s' MCP 서버를 찾을 수 없습니다.\n사용 가능한 서버: excel, postgres, filesystem, github, memory", targetMcp);
            }
            String statusText = isRunning ? "🟢 실행중" : "⚫ 정지";
            return String.format("'%s' MCP 서버 상태: %s (포트: %d)",
                targetMcp, statusText, mcpServerManagerService.getMcpPort(targetMcp));
        }

        StringBuilder sb = new StringBuilder();
        sb.append("MCP 서버 실행 상태:\n\n");

        for (Map.Entry<String, Boolean> entry : status.entrySet()) {
            String emoji = entry.getValue() ? "🟢" : "⚫";
            String statusText = entry.getValue() ? "실행중" : "정지";
            sb.append(String.format("%s %s: %s\n", emoji, entry.getKey(), statusText));
        }

        return sb.toString();
    }

    private String handleStartMcp(String originalMessage) {
        String targetMcp = extractMcpName(originalMessage);
        if (targetMcp == null) {
            return "시작할 MCP 서버 이름을 알려주세요.\n예: '엑셀 MCP 시작해줘' 또는 'excel 서버 켜줘'";
        }

        String mcpId = MCP_SERVER_IDS.get(targetMcp.toLowerCase());
        if (mcpId == null) {
            return String.format("'%s' MCP 서버를 찾을 수 없습니다.\n사용 가능한 서버: excel, postgres, filesystem, github, memory", targetMcp);
        }

        if (mcpServerManagerService.isMcpServerRunning(mcpId)) {
            return String.format("'%s' MCP 서버가 이미 실행중입니다.", mcpId);
        }

        try {
            mcpServerManagerService.startMcpServer(mcpId);
            Thread.sleep(1500);
            boolean running = mcpServerManagerService.isMcpServerRunning(mcpId);
            if (running) {
                return String.format("✅ '%s' MCP 서버를 시작했습니다. (포트: %d)", mcpId, mcpServerManagerService.getMcpPort(mcpId));
            } else {
                return String.format("⚠️ '%s' MCP 서버 시작 명령을 실행했지만, 실행 상태 확인이 어렵습니다. 잠시 후 상태를 확인해주세요.", mcpId);
            }
        } catch (Exception e) {
            log.error("MCP 서버 시작 실패: {}", mcpId, e);
            return String.format("❌ '%s' MCP 서버 시작에 실패했습니다: %s", mcpId, e.getMessage());
        }
    }

    private String handleStopMcp(String originalMessage) {
        String targetMcp = extractMcpName(originalMessage);
        if (targetMcp == null) {
            return "중지할 MCP 서버 이름을 알려주세요.\n예: '엑셀 MCP 중지해줘' 또는 'excel 서버 꺼줘'";
        }

        String mcpId = MCP_SERVER_IDS.get(targetMcp.toLowerCase());
        if (mcpId == null) {
            return String.format("'%s' MCP 서버를 찾을 수 없습니다.\n사용 가능한 서버: excel, postgres, filesystem, github, memory", targetMcp);
        }

        if (!mcpServerManagerService.isMcpServerRunning(mcpId)) {
            return String.format("'%s' MCP 서버가 이미 정지되어 있습니다.", mcpId);
        }

        try {
            mcpServerManagerService.stopMcpServer(mcpId);
            return String.format("✅ '%s' MCP 서버를 중지했습니다.", mcpId);
        } catch (Exception e) {
            log.error("MCP 서버 중지 실패: {}", mcpId, e);
            return String.format("❌ '%s' MCP 서버 중지에 실패했습니다: %s", mcpId, e.getMessage());
        }
    }

    private String extractMcpName(String message) {
        if (message == null) return null;
        String lower = message.toLowerCase();

        for (Map.Entry<String, String> entry : MCP_SERVER_IDS.entrySet()) {
            if (lower.contains(entry.getKey())) {
                return entry.getValue();
            }
        }

        return null;
    }

    private String chatWithMcpContext(ChatRequest request) {
        List<Mcp> registeredMcps = mcpRepository.findAll();
        Map<String, Boolean> serverStatus = mcpServerManagerService.getMcpServerStatus();

        StringBuilder systemPrompt = new StringBuilder();
        systemPrompt.append("당신은 MCP (Model Context Protocol) 서버 관리 전문가입니다.\n\n");
        systemPrompt.append("**지침:**\n");
        systemPrompt.append("- 오직 MCP 관련 질문에만 답하세요.\n");
        systemPrompt.append("- MCP 서버 목록, 상태, 시작, 중지, 도구 사용, 프로토콜 등에 대한 질문에만 응답하세요.\n");
        systemPrompt.append("- MCP와 무관한 질문에는 'MCP 관리 어시스턴트입니다. MCP 서버 관리 (목록 조회, 시작/중지, 상태 확인 등)에 대한 질문만 답변 가능합니다.'라고 답하세요.\n\n");
        systemPrompt.append("**등록된 MCP 서버:**\n");
        if (registeredMcps.isEmpty()) {
            systemPrompt.append("- 없음\n");
        } else {
            for (Mcp mcp : registeredMcps) {
                boolean running = serverStatus.getOrDefault(mcp.getName(), false);
                systemPrompt.append(String.format("- %s: %s (%s)\n", mcp.getName(),
                    mcp.getEndpointUrl(), running ? "실행중" : "정지"));
            }
        }
        systemPrompt.append("\n**사용 가능한 MCP 서버:**\n");
        systemPrompt.append("- excel: 엑셀 생성/편집 (포트 8000)\n");
        systemPrompt.append("- postgres: PostgreSQL (포트 8001)\n");
        systemPrompt.append("- filesystem: 파일 시스템 접근 (포트 8002)\n");
        systemPrompt.append("- github: GitHub API (포트 8003)\n");
        systemPrompt.append("- memory: 메모리 저장 (포트 8004)\n\n");
        systemPrompt.append("**서버 실행 상태:**\n");
        for (Map.Entry<String, Boolean> entry : serverStatus.entrySet()) {
            systemPrompt.append(String.format("- %s: %s\n", entry.getKey(),
                entry.getValue() ? "실행중" : "정지"));
        }

        ChatClient chatClient = chatClientBuilder.build();
        String response = chatClient.prompt()
                .system(systemPrompt.toString())
                .user(request.getMessage())
                .call()
                .content();

        log.debug("MCP chat response: {}", response);
        return response;
    }

    private McpResponse toResponse(Mcp mcp) {
        return McpResponse.builder()
                .id(mcp.getId())
                .name(mcp.getName())
                .endpointUrl(mcp.getEndpointUrl())
                .status(mcp.getStatus())
                .createdAt(mcp.getCreatedAt())
                .build();
    }
}