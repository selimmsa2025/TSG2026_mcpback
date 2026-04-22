package com.intelligence.mcp.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "api_master", schema = "hoons")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApiMaster {

    @Id
    @Column(name = "api_id", length = 50)
    private String apiId;

    @Column(name = "api_nm", nullable = false, length = 100)
    private String apiNm;

    @Column(name = "api_url", nullable = false)
    private String apiUrl;

    @Column(name = "api_method", length = 10)
    private String apiMethod;

    @Column(name = "api_desc", columnDefinition = "TEXT")
    private String apiDesc;

    @Column(name = "res_type", length = 50)
    private String resType;

    @Column(name = "reg_dt")
    private LocalDateTime regDt;
}