package com.intelligence.mcp.service;

import com.intelligence.mcp.dto.McpCatalogItem;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class McpCatalogService {

    public List<McpCatalogItem> getCatalog() {
        return List.of(
            McpCatalogItem.builder()
                .id("excel")
                .name("Excel MCP")
                .description("Excel 파일 읽기, 쓰기, 수정, 서식 적용")
                .category("office")
                .defaultUrl("http://localhost:8000/mcp")
                .installCommand("uvx excel-mcp-server streamable-http")
                .build(),
            McpCatalogItem.builder()
                .id("postgres")
                .name("PostgreSQL MCP")
                .description("PostgreSQL 데이터베이스 조회, 삽입, 수정, 삭제")
                .category("database")
                .defaultUrl("http://localhost:8001/mcp")
                .installCommand("uvx postgres-mcp-server")
                .build(),
            McpCatalogItem.builder()
                .id("filesystem")
                .name("FileSystem MCP")
                .description("로컬 파일 시스템 읽기, 쓰기, 검색")
                .category("system")
                .defaultUrl("http://localhost:8002/mcp")
                .installCommand("uvx filesystem-mcp-server")
                .build(),
            McpCatalogItem.builder()
                .id("github")
                .name("GitHub MCP")
                .description("GitHub 저장소, 이슈, PR 관리")
                .category("devtools")
                .defaultUrl("http://localhost:8003/mcp")
                .installCommand("uvx github-mcp-server")
                .build(),
            McpCatalogItem.builder()
                .id("memory")
                .name("Memory MCP")
                .description("벡터 데이터베이스 기반 메모리/지식 저장")
                .category("ai")
                .defaultUrl("http://localhost:8004/mcp")
                .installCommand("uvx memory-mcp-server")
                .build()
        );
    }
}