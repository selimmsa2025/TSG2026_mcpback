package com.intelligence.mcp.dto;

import lombok.*;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatRequest {
    private String message;
    private List<String> mcpServers;
    private String filePath;
}