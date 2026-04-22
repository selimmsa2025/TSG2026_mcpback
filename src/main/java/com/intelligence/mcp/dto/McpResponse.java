package com.intelligence.mcp.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class McpResponse {
    private Long id;
    private String name;
    private String endpointUrl;
    private String status;
    private LocalDateTime createdAt;
}