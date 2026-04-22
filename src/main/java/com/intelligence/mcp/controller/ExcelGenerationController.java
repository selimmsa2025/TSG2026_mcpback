package com.intelligence.mcp.controller;

import com.intelligence.mcp.service.ExcelGenerationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/excel")
@RequiredArgsConstructor
public class ExcelGenerationController {

    private final ExcelGenerationService excelGenerationService;

    @PostMapping("/generate/{apiId}")
    public String generateExcel(@PathVariable String apiId) {
        try {
            String filePath = excelGenerationService.generateApiSpecExcel(apiId);
            return "{\"status\":\"success\",\"filePath\":\"" + filePath + "\"}";
        } catch (Exception e) {
            return "{\"status\":\"error\",\"message\":\"" + e.getMessage() + "\"}";
        }
    }

    }