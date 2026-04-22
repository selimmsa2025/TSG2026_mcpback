package com.intelligence.mcp.controller;

import com.intelligence.mcp.dto.McpCatalogItem;
import com.intelligence.mcp.service.McpCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/mcps/catalog")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class McpCatalogController {
    private final McpCatalogService catalogService;

    @GetMapping
    public ResponseEntity<List<McpCatalogItem>> getCatalog() {
        return ResponseEntity.ok(catalogService.getCatalog());
    }
}