package com.intelligence.mcp.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiSpecDetailsDto {
    private Integer specId;
    private String apiId;
    private String section;
    private Integer seq;
    private String itemNmEn;
    private String itemNmKo;
    private String isRequired;
    private String dataType;
    private Integer dataLen;
    private String itemDesc;
    private LocalDateTime regDt;
}