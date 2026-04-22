package com.intelligence.mcp.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class McpRequest {
    private String name;
    private String endpointUrl;
    private String status;
}