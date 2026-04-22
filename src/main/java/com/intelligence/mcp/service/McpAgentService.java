package com.intelligence.mcp.service;

import com.intelligence.mcp.dto.*;
import com.intelligence.mcp.entity.Mcp;
import com.intelligence.mcp.repository.McpRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class McpAgentService {
    private final McpRepository mcpRepository;
    private final McpServerManagerService mcpServerManagerService;
    private final ApiMasterService apiMasterService;
    private final ExcelGenerationService excelGenerationService;
    private final McpCatalogService catalogService;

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

    public AgentResponse chat(AgentRequest request) {
        String sessionId = request.getSessionId();
        String message = request.getMessage() != null ? request.getMessage().toLowerCase().trim() : "";
        Map<String, Object> context = request.getContext();

        log.info("Agent request - sessionId: {}, message: {}", sessionId, message);

        try {
            if (isListMcpsRequest(message)) {
                return handleListMcps(sessionId);
            }

            if (isCreateMcpRequest(message)) {
                return handleCreateMcp(sessionId, message, context);
            }

            if (isUpdateMcpRequest(message)) {
                return handleUpdateMcp(sessionId, message, context);
            }

            if (isDeleteMcpRequest(message)) {
                return handleDeleteMcp(sessionId, message);
            }

            if (isStartServerRequest(message)) {
                return handleStartServer(sessionId, message);
            }

            if (isStopServerRequest(message)) {
                return handleStopServer(sessionId, message);
            }

            if (isStatusRequest(message)) {
                return handleServerStatus(sessionId, message);
            }

            if (isCatalogRequest(message)) {
                return handleCatalog(sessionId);
            }

            if (isListApisRequest(message)) {
                return handleListApis(sessionId);
            }

            if (isGenerateExcelRequest(message)) {
                return handleGenerateExcel(sessionId, message, context);
            }

            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message("MCP Agent입니다. MCP 서버 관리, 엑셀 생성, API 조회等功能을 제공합니다.\n\n사용 가능한 명령어:\n- MCP 목록 조회\n- MCP 시작/중지\n- 서버 상태 확인\n- 엑셀 생성\n- API 목록 조회")
                    .result(Map.of("action", "HELP"))
                    .build();

        } catch (Exception e) {
            log.error("Agent error: {}", e.getMessage(), e);
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message("处理 중 오류가 발생했습니다: " + e.getMessage())
                    .result(Map.of("action", "ERROR", "error", e.getMessage()))
                    .build();
        }
    }

    private boolean isListMcpsRequest(String message) {
        return message.contains("mcp") &&
                (message.contains("목록") || message.contains("리스트") || message.contains("list") || message.contains("어떤"));
    }

    private boolean isCreateMcpRequest(String message) {
        return (message.contains("생성") || message.contains("추가") || message.contains("만들")) &&
                (message.contains("mcp") || message.contains("서버"));
    }

    private boolean isUpdateMcpRequest(String message) {
        return message.contains("수정") || message.contains("변경") ||
                message.contains("update") || message.contains("바꾸");
    }

    private boolean isDeleteMcpRequest(String message) {
        return message.contains("삭제") || message.contains("지우") ||
                message.contains("delete") || message.contains("제거");
    }

    private boolean isStartServerRequest(String message) {
        return message.contains("시작") || message.contains(" 켜") ||
                message.contains("start") || message.contains("launch") ||
                (message.contains("실행") && !message.contains("중지"));
    }

    private boolean isStopServerRequest(String message) {
        return message.contains("중지") || message.contains("종료") ||
                message.contains("꺼") || message.contains("stop") ||
                message.contains("kill");
    }

    private boolean isStatusRequest(String message) {
        return message.contains("상태") || message.contains("status") ||
                message.contains("실행") || message.contains("돌아가고");
    }

    private boolean isCatalogRequest(String message) {
        return message.contains("사용 가능한") || message.contains("가능한") ||
                message.contains("catalog") || message.contains("어떤");
    }

    private boolean isListApisRequest(String message) {
        return (message.contains("api") && (message.contains("목록") || message.contains("리스트"))) ||
                message.contains("api 목록") || message.contains("apis");
    }

    private boolean isGenerateExcelRequest(String message) {
        return (message.contains("엑셀") || message.contains("excel") || message.contains("xlsx")) &&
                (message.contains("생성") || message.contains("만들") || message.contains("뽑"));
    }

    private AgentResponse handleListMcps(String sessionId) {
        List<Mcp> mcps = mcpRepository.findAll();
        Map<String, Boolean> serverStatus = mcpServerManagerService.getMcpServerStatus();

        List<Map<String, Object>> items = mcps.stream()
                .map(mcp -> {
                    Map<String, Object> item = new HashMap<>();
                    item.put("name", mcp.getName());
                    item.put("endpointUrl", mcp.getEndpointUrl());
                    item.put("status", serverStatus.getOrDefault(mcp.getName(), false) ? "running" : "stopped");
                    return item;
                })
                .collect(Collectors.toList());

        StringBuilder sb = new StringBuilder();
        sb.append("현재 등록된 MCP 서버 목록:\n\n");
        for (Mcp mcp : mcps) {
            boolean running = serverStatus.getOrDefault(mcp.getName(), false);
            String statusText = running ? "실행중" : "정지";
            sb.append(String.format("- %s: %s (%s)\n", mcp.getName(), mcp.getEndpointUrl(), statusText));
        }

        if (mcps.isEmpty()) {
            sb.append("등록된 MCP 서버가 없습니다.");
        }

        return AgentResponse.builder()
                .sessionId(sessionId)
                .status("COMPLETED")
                .message(sb.toString())
                .result(Map.of("action", "LIST", "items", items))
                .build();
    }

    private AgentResponse handleCreateMcp(String sessionId, String message, Map<String, Object> context) {
        String name = extractMcpName(message);
        if (name == null) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("NEED_INPUT")
                    .message("MCP 서버 이름을 입력해주세요.")
                    .question("MCP 서버 이름 (excel, postgres, filesystem, github, memory 중 하나)")
                    .build();
        }

        String endpointUrl = "http://localhost:" + getDefaultPort(name);
        Mcp mcp = Mcp.builder()
                .name(name)
                .endpointUrl(endpointUrl)
                .status("active")
                .build();
        mcpRepository.save(mcp);

        return AgentResponse.builder()
                .sessionId(sessionId)
                .status("COMPLETED")
                .message(name + " MCP 서버가 추가되었습니다.")
                .result(Map.of("action", "CREATE", "name", name, "endpointUrl", endpointUrl))
                .build();
    }

    private AgentResponse handleUpdateMcp(String sessionId, String message, Map<String, Object> context) {
        String name = extractMcpName(message);
        if (name == null) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("NEED_INPUT")
                    .message("수정할 MCP 서버 이름을 입력해주세요.")
                    .question("MCP 서버 이름")
                    .build();
        }

        Optional<Mcp> existing = mcpRepository.findByName(name);
        if (existing.isEmpty()) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message(name + " MCP 서버를 찾을 수 없습니다.")
                    .result(Map.of("action", "UPDATE", "error", "not found"))
                    .build();
        }

        String newUrl = extractUrl(message, context);
        Mcp mcp = existing.get();
        if (newUrl != null) {
            mcp.setEndpointUrl(newUrl);
            mcpRepository.save(mcp);
        }

        return AgentResponse.builder()
                .sessionId(sessionId)
                .status("COMPLETED")
                .message(name + " MCP 서버 정보가 수정되었습니다.")
                .result(Map.of("action", "UPDATE", "name", name, "endpointUrl", newUrl))
                .build();
    }

    private AgentResponse handleDeleteMcp(String sessionId, String message) {
        String name = extractMcpName(message);
        if (name == null) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("NEED_INPUT")
                    .message("삭제할 MCP 서버 이름을 입력해주세요.")
                    .question("MCP 서버 이름")
                    .build();
        }

        Optional<Mcp> existing = mcpRepository.findByName(name);
        if (existing.isEmpty()) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message(name + " MCP 서버를 찾을 수 없습니다.")
                    .result(Map.of("action", "DELETE", "error", "not found"))
                    .build();
        }

        mcpRepository.delete(existing.get());

        return AgentResponse.builder()
                .sessionId(sessionId)
                .status("COMPLETED")
                .message(name + " MCP 서버가 삭제되었습니다.")
                .result(Map.of("action", "DELETE", "name", name))
                .build();
    }

    private AgentResponse handleStartServer(String sessionId, String message) {
        String name = extractMcpName(message);
        if (name == null) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("NEED_INPUT")
                    .message("시작할 MCP 서버 이름을 입력해주세요.")
                    .question("서버 이름 (excel, postgres, filesystem, github, memory)")
                    .build();
        }

        String mcpId = MCP_SERVER_IDS.get(name.toLowerCase());
        if (mcpId == null) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message("'" + name + "' MCP 서버를 찾을 수 없습니다.")
                    .result(Map.of("action", "START", "error", "not found"))
                    .build();
        }

        if (mcpServerManagerService.isMcpServerRunning(mcpId)) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message("'" + mcpId + "' MCP 서버가 이미 실행중입니다.")
                    .result(Map.of("action", "START", "name", mcpId, "status", "already running"))
                    .build();
        }

        try {
            mcpServerManagerService.startMcpServer(mcpId);
            int port = mcpServerManagerService.getMcpPort(mcpId);

            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message("'" + mcpId + "' MCP 서버가 시작되었습니다. (포트: " + port + ")")
                    .result(Map.of("action", "START", "name", mcpId, "port", port, "status", "running"))
                    .build();
        } catch (Exception e) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message("'" + mcpId + "' MCP 서버 시작에 실패했습니다: " + e.getMessage())
                    .result(Map.of("action", "START", "error", e.getMessage()))
                    .build();
        }
    }

    private AgentResponse handleStopServer(String sessionId, String message) {
        String name = extractMcpName(message);
        if (name == null) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("NEED_INPUT")
                    .message("중지할 MCP 서버 이름을 입력해주세요.")
                    .question("서버 이름 (excel, postgres, filesystem, github, memory)")
                    .build();
        }

        String mcpId = MCP_SERVER_IDS.get(name.toLowerCase());
        if (mcpId == null) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message("'" + name + "' MCP 서버를 찾을 수 없습니다.")
                    .result(Map.of("action", "STOP", "error", "not found"))
                    .build();
        }

        if (!mcpServerManagerService.isMcpServerRunning(mcpId)) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message("'" + mcpId + "' MCP 서버가 이미 정지되어 있습니다.")
                    .result(Map.of("action", "STOP", "name", mcpId, "status", "already stopped"))
                    .build();
        }

        try {
            mcpServerManagerService.stopMcpServer(mcpId);

            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message("'" + mcpId + "' MCP 서버가 중지되었습니다.")
                    .result(Map.of("action", "STOP", "name", mcpId, "status", "stopped"))
                    .build();
        } catch (Exception e) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message("'" + mcpId + "' MCP 서버 중지에 실패했습니다: " + e.getMessage())
                    .result(Map.of("action", "STOP", "error", e.getMessage()))
                    .build();
        }
    }

    private AgentResponse handleServerStatus(String sessionId, String message) {
        Map<String, Boolean> status = mcpServerManagerService.getMcpServerStatus();
        String targetMcp = extractMcpName(message);

        if (targetMcp != null) {
            Boolean isRunning = status.get(targetMcp);
            if (isRunning == null) {
                return AgentResponse.builder()
                        .sessionId(sessionId)
                        .status("COMPLETED")
                        .message("'" + targetMcp + "' MCP 서버를 찾을 수 없습니다.")
                        .result(Map.of("action", "STATUS", "error", "not found"))
                        .build();
            }

            int port = mcpServerManagerService.getMcpPort(targetMcp);
            String statusText = isRunning ? "running" : "stopped";

            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message("'" + targetMcp + "' MCP 서버 상태: " + statusText + " (포트: " + port + ")")
                    .result(Map.of("action", "STATUS", "name", targetMcp, "port", port, "status", statusText))
                    .build();
        }

        Map<String, Object> servers = new HashMap<>();
        for (Map.Entry<String, Boolean> entry : status.entrySet()) {
            servers.put(entry.getKey(), Map.of(
                    "running", entry.getValue(),
                    "port", mcpServerManagerService.getMcpPort(entry.getKey())
            ));
        }

        StringBuilder sb = new StringBuilder();
        sb.append("MCP 서버 실행 상태:\n\n");
        for (Map.Entry<String, Boolean> entry : status.entrySet()) {
            String statusText = entry.getValue() ? "실행중" : "정지";
            sb.append(String.format("- %s: %s\n", entry.getKey(), statusText));
        }

        return AgentResponse.builder()
                .sessionId(sessionId)
                .status("COMPLETED")
                .message(sb.toString())
                .result(Map.of("action", "STATUS", "servers", servers))
                .build();
    }

    private AgentResponse handleCatalog(String sessionId) {
        List<McpCatalogItem> catalog = catalogService.getCatalog();

        List<Map<String, String>> catalogList = catalog.stream()
                .map(item -> Map.of(
                        "name", item.getName() != null ? item.getName() : "",
                        "description", item.getDescription() != null ? item.getDescription() : "",
                        "category", item.getCategory() != null ? item.getCategory() : "",
                        "installCommand", item.getInstallCommand() != null ? item.getInstallCommand() : ""
                ))
                .collect(Collectors.toList());

        StringBuilder sb = new StringBuilder();
        sb.append("사용 가능한 MCP 서버 목록:\n\n");
        for (McpCatalogItem item : catalog) {
            sb.append(String.format("- %s: %s\n", item.getName(), item.getDescription()));
        }

        return AgentResponse.builder()
                .sessionId(sessionId)
                .status("COMPLETED")
                .message(sb.toString())
                .result(Map.of("action", "CATALOG", "catalog", catalogList))
                .build();
    }

    private AgentResponse handleListApis(String sessionId) {
        List<ApiMasterDto> apis = apiMasterService.getAllApis();

        List<Map<String, Object>> items = apis.stream()
                .map(api -> {
                    Map<String, Object> item = new HashMap<>();
                    item.put("apiId", api.getApiId());
                    item.put("apiNm", api.getApiNm());
                    item.put("apiUrl", api.getApiUrl());
                    item.put("apiMethod", api.getApiMethod());
                    return item;
                })
                .collect(Collectors.toList());

        StringBuilder sb = new StringBuilder();
        sb.append("등록된 API 목록 (총 ").append(apis.size()).append("개):\n\n");
        for (ApiMasterDto api : apis) {
            sb.append(String.format("- %s %s: %s\n", api.getApiMethod(), api.getApiNm(), api.getApiUrl()));
        }

        if (apis.isEmpty()) {
            sb.append("등록된 API가 없습니다.");
        }

        return AgentResponse.builder()
                .sessionId(sessionId)
                .status("COMPLETED")
                .message(sb.toString())
                .result(Map.of("action", "LIST_APIS", "items", items))
                .build();
    }

    private AgentResponse handleGenerateExcel(String sessionId, String message, Map<String, Object> context) {
        List<ApiMasterDto> apis = apiMasterService.getAllApis();

        if (apis.isEmpty()) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message("Registration된 API가 없어서 엑셀을 생성할 수 없습니다.")
                    .result(Map.of("action", "GENERATE_EXCEL", "error", "no apis"))
                    .build();
        }

        String apiId = context != null ? (String) context.get("apiId") : null;
        if (apiId == null) {
            apiId = extractApiId(message, apis);
        }

        if (apiId == null) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("NEED_INPUT")
                    .message("생성할 API를 specific해주세요.")
                    .question("API ID 또는 API 이름")
                    .build();
        }

        try {
            String filePath = excelGenerationService.generateApiSpecExcel(apiId);

            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message("엑셀 파일이 생성되었습니다: " + filePath)
                    .result(Map.of("action", "GENERATE_EXCEL", "apiId", apiId, "documentUrl", filePath, "documentType", "EXCEL"))
                    .build();
        } catch (Exception e) {
            return AgentResponse.builder()
                    .sessionId(sessionId)
                    .status("COMPLETED")
                    .message("엑셀 생성에 실패했습니다: " + e.getMessage())
                    .result(Map.of("action", "GENERATE_EXCEL", "error", e.getMessage()))
                    .build();
        }
    }

    private String extractMcpName(String message) {
        if (message == null) return null;

        for (Map.Entry<String, String> entry : MCP_SERVER_IDS.entrySet()) {
            if (message.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private String extractUrl(String message, Map<String, Object> context) {
        if (context != null && context.containsKey("endpointUrl")) {
            return (String) context.get("endpointUrl");
        }
        return null;
    }

    private String extractApiId(String message, List<ApiMasterDto> apis) {
        for (ApiMasterDto api : apis) {
            String apiIdLower = api.getApiId() != null ? api.getApiId().toLowerCase() : "";
            String apiNmLower = api.getApiNm() != null ? api.getApiNm().toLowerCase() : "";

            if (message.contains(apiIdLower) || message.contains(apiNmLower)) {
                return api.getApiId();
            }
        }
        return null;
    }

    private int getDefaultPort(String name) {
        return switch (name.toLowerCase()) {
            case "excel" -> 8000;
            case "postgres" -> 8001;
            case "filesystem" -> 8002;
            case "github" -> 8003;
            case "memory" -> 8004;
            default -> 8000;
        };
    }
}