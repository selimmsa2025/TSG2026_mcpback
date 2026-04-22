package com.intelligence.mcp.service;

import com.intelligence.mcp.entity.ApiMaster;
import com.intelligence.mcp.entity.ApiSpecDetails;
import com.intelligence.mcp.repository.ApiMasterRepository;
import com.intelligence.mcp.repository.ApiSpecDetailsRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@Slf4j
public class ExcelGenerationService {

    private static final String MCP_URL = "http://localhost:8000/mcp";
    private static final MediaType JSON_MEDIA_TYPE = MediaType.parse("application/json; charset=utf-8");

    private final ApiMasterRepository apiMasterRepository;
    private final ApiSpecDetailsRepository apiSpecDetailsRepository;
    private final OkHttpClient okHttpClient;
    private final ObjectMapper mapper;

    @Value("${excel.output.dir:excel_files}")
    private String excelOutputDir;

    public ExcelGenerationService(ApiMasterRepository apiMasterRepository,
                                  ApiSpecDetailsRepository apiSpecDetailsRepository) {
        this.apiMasterRepository = apiMasterRepository;
        this.apiSpecDetailsRepository = apiSpecDetailsRepository;
        this.mapper = new ObjectMapper();
        this.okHttpClient = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();
    }

    public String generateApiSpecExcel(String apiId) throws Exception {
        ApiMaster apiMaster = apiMasterRepository.findById(apiId)
            .orElseThrow(() -> new Exception("API not found: " + apiId));

        List<ApiSpecDetails> specDetails = apiSpecDetailsRepository.findByApiIdOrderBySectionAscSeqAsc(apiId);

        String fileName = apiMaster.getApiNm().replaceAll("[^a-zA-Z0-9가-힣]", "_") + "_API_SPEC.xlsx";
        Path outputDir = Paths.get(excelOutputDir);
        Files.createDirectories(outputDir);

        AtomicInteger requestIdCounter = new AtomicInteger(1);

        String sessionId = mcpInitialize(requestIdCounter);
        log.info("MCP session established: {}", sessionId);

        ObjectNode createArgs = mapper.createObjectNode();
        createArgs.put("filepath", fileName);
        callMcpTool(sessionId, "create_workbook", createArgs, requestIdCounter);
        log.info("Workbook created: {}", fileName);

        ArrayNode dataArray = buildExcelData(apiMaster, specDetails);
        ObjectNode writeArgs = mapper.createObjectNode();
        writeArgs.put("filepath", fileName);
        writeArgs.put("sheet_name", "Sheet1");
        writeArgs.set("data", dataArray);
        writeArgs.put("start_cell", "A1");
        callMcpTool(sessionId, "write_data_to_excel", writeArgs, requestIdCounter);
        log.info("Data written to workbook");

        ObjectNode formatArgs = mapper.createObjectNode();
        formatArgs.put("filepath", fileName);
        formatArgs.put("sheet_name", "Sheet1");
        formatArgs.put("start_cell", "A1");
        formatArgs.put("end_cell", "G1");
        formatArgs.put("bold", true);
        formatArgs.put("bg_color", "4472C4");
        formatArgs.put("font_color", "FFFFFF");
        formatArgs.put("font_size", 11);
        callMcpTool(sessionId, "format_range", formatArgs, requestIdCounter);
        log.info("Header formatting applied");

        ObjectNode formatArgs2 = mapper.createObjectNode();
        formatArgs2.put("filepath", fileName);
        formatArgs2.put("sheet_name", "Sheet1");
        formatArgs2.put("start_cell", "A3");
        formatArgs2.put("end_cell", "B3");
        formatArgs2.put("bold", true);
        formatArgs2.put("bg_color", "D6E4F0");
        formatArgs2.put("font_size", 10);
        callMcpTool(sessionId, "format_range", formatArgs2, requestIdCounter);

        int specHeaderRow = 4;
        String specHeaderCell = "A" + specHeaderRow;
        String specHeaderEndCell = "G" + specHeaderRow;
        ObjectNode formatArgs3 = mapper.createObjectNode();
        formatArgs3.put("filepath", fileName);
        formatArgs3.put("sheet_name", "Sheet1");
        formatArgs3.put("start_cell", specHeaderCell);
        formatArgs3.put("end_cell", specHeaderEndCell);
        formatArgs3.put("bold", true);
        formatArgs3.put("bg_color", "4472C4");
        formatArgs3.put("font_color", "FFFFFF");
        formatArgs3.put("font_size", 10);
        callMcpTool(sessionId, "format_range", formatArgs3, requestIdCounter);
        log.info("Spec header formatting applied");

        log.info("Excel file generated successfully: {}", fileName);
        String fullPath = outputDir.resolve(fileName).toAbsolutePath().toString();
        return fullPath;
    }

    /**
     * Excel 데이터 2D 배열 구성:
     * Row 1: API 기본정보 헤더 / Row 2: 값 / Row 3: 빈 행 / Row 4: 스펙 헤더 / Row 5~: 스펙 데이터
     */
    private ArrayNode buildExcelData(ApiMaster apiMaster, List<ApiSpecDetails> specDetails) {
        ArrayNode dataArray = mapper.createArrayNode();

        ArrayNode headerRow = mapper.createArrayNode();
        headerRow.add("API명");
        headerRow.add("URL");
        headerRow.add("Method");
        headerRow.add("설명");
        headerRow.add("응답타입");
        headerRow.add("");
        headerRow.add("");
        dataArray.add(headerRow);

        ArrayNode valueRow = mapper.createArrayNode();
        valueRow.add(nullSafe(apiMaster.getApiNm()));
        valueRow.add(nullSafe(apiMaster.getApiUrl()));
        valueRow.add(nullSafe(apiMaster.getApiMethod()));
        valueRow.add(nullSafe(apiMaster.getApiDesc()));
        valueRow.add(nullSafe(apiMaster.getResType()));
        valueRow.add("");
        valueRow.add("");
        dataArray.add(valueRow);

        ArrayNode emptyRow = mapper.createArrayNode();
        for (int i = 0; i < 7; i++) emptyRow.add("");
        dataArray.add(emptyRow);

        ArrayNode specHeaderRow = mapper.createArrayNode();
        specHeaderRow.add("구분");
        specHeaderRow.add("항목명(한글)");
        specHeaderRow.add("항목명(영어)");
        specHeaderRow.add("필수");
        specHeaderRow.add("데이터타입");
        specHeaderRow.add("길이");
        specHeaderRow.add("설명");
        dataArray.add(specHeaderRow);

        for (ApiSpecDetails spec : specDetails) {
            ArrayNode row = mapper.createArrayNode();
            row.add(nullSafe(spec.getSection()));
            row.add(nullSafe(spec.getItemNmKo()));
            row.add(nullSafe(spec.getItemNmEn()));
            row.add(nullSafe(spec.getIsRequired()));
            row.add(nullSafe(spec.getDataType()));
            row.add(spec.getDataLen() != null ? spec.getDataLen().toString() : "");
            row.add(nullSafe(spec.getItemDesc()));
            dataArray.add(row);
        }

        return dataArray;
    }

    private String mcpInitialize(AtomicInteger idCounter) throws Exception {
        ObjectNode params = mapper.createObjectNode();
        params.put("protocolVersion", "2024-11-05");
        params.putObject("capabilities");

        ObjectNode clientInfo = mapper.createObjectNode();
        clientInfo.put("name", "mcp-backend");
        clientInfo.put("version", "1.0");
        params.set("clientInfo", clientInfo);

        ObjectNode rpc = mapper.createObjectNode();
        rpc.put("jsonrpc", "2.0");
        rpc.put("method", "initialize");
        rpc.set("params", params);
        rpc.put("id", idCounter.getAndIncrement());

        Request request = new Request.Builder()
            .url(MCP_URL)
            .post(RequestBody.create(mapper.writeValueAsString(rpc), JSON_MEDIA_TYPE))
            .addHeader("Accept", "application/json, text/event-stream")
            .build();

        try (Response response = okHttpClient.newCall(request).execute()) {
            String sessionId = response.header("mcp-session-id");
            if (sessionId == null || sessionId.isBlank()) {
                throw new Exception("MCP initialize 응답에 mcp-session-id 헤더가 없습니다");
            }
            String body = response.body() != null ? response.body().string() : "";
            log.debug("MCP init response: {}", body);
            return sessionId;
        }
    }

    private String callMcpTool(String sessionId, String toolName, ObjectNode arguments,
                               AtomicInteger idCounter) throws Exception {
        ObjectNode params = mapper.createObjectNode();
        params.put("name", toolName);
        params.set("arguments", arguments);

        ObjectNode rpc = mapper.createObjectNode();
        rpc.put("jsonrpc", "2.0");
        rpc.put("method", "tools/call");
        rpc.set("params", params);
        rpc.put("id", idCounter.getAndIncrement());

        String jsonBody = mapper.writeValueAsString(rpc);
        log.debug("MCP tools/call request [{}]: {}", toolName, jsonBody);

        Request request = new Request.Builder()
            .url(MCP_URL)
            .post(RequestBody.create(jsonBody, JSON_MEDIA_TYPE))
            .addHeader("Accept", "application/json, text/event-stream")
            .addHeader("mcp-session-id", sessionId)
            .build();

        try (Response response = okHttpClient.newCall(request).execute()) {
            String rawBody = response.body() != null ? response.body().string() : "";
            log.debug("MCP tools/call response [{}]: {}", toolName, rawBody);

            if (!response.isSuccessful()) {
                throw new Exception("MCP tools/call [" + toolName + "] HTTP " + response.code() + ": " + rawBody);
            }

            // SSE 응답에서 JSON 추출
            String jsonStr = extractJsonFromSse(rawBody);
            JsonNode root = mapper.readTree(jsonStr);

            JsonNode errorNode = root.get("error");
            if (errorNode != null) {
                throw new Exception("MCP tools/call [" + toolName + "] error: " + errorNode.toString());
            }

            JsonNode result = root.get("result");
            if (result != null && result.has("isError") && result.get("isError").asBoolean()) {
                String errMsg = "";
                if (result.has("content") && result.get("content").isArray()) {
                    for (JsonNode item : result.get("content")) {
                        if (item.has("text")) {
                            errMsg = item.get("text").asText();
                            break;
                        }
                    }
                }
                throw new Exception("MCP tools/call [" + toolName + "] returned error: " + errMsg);
            }

            if (result != null && result.has("content") && result.get("content").isArray()) {
                for (JsonNode item : result.get("content")) {
                    if (item.has("text")) {
                        return item.get("text").asText();
                    }
                }
            }

            return rawBody;
        }
    }

    /**
     * SSE 형식 응답에서 JSON 데이터 추출.
     * "event: message\ndata: {json}\n\n" → "{json}"
     */
    private String extractJsonFromSse(String sseResponse) {
        if (sseResponse == null || sseResponse.isBlank()) {
            return sseResponse;
        }
        int dataIndex = sseResponse.indexOf("data:");
        if (dataIndex >= 0) {
            String afterData = sseResponse.substring(dataIndex + 5).trim();
            int newlineIdx = afterData.indexOf("\n\n");
            if (newlineIdx >= 0) {
                return afterData.substring(0, newlineIdx).trim();
            }
            return afterData.trim();
        }
        return sseResponse;
    }

    private String nullSafe(String value) {
        return value != null ? value : "";
    }
}
