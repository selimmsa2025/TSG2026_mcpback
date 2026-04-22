package com.intelligence.mcp.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class McpCatalogItem {
    private String id;
    private String name;
    private String description;
    private String category;
    private String defaultUrl;
    private String installCommand;
}