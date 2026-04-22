package com.intelligence.mcp.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiMasterDto {
    private String apiId;
    private String apiNm;
    private String apiUrl;
    private String apiMethod;
    private String apiDesc;
    private String resType;
    private LocalDateTime regDt;
}