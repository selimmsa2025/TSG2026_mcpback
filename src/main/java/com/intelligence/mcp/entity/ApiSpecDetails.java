package com.intelligence.mcp.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "api_spec_details", schema = "hoons")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApiSpecDetails {

    @Id
    @Column(name = "spec_id")
    private Integer specId;

    @Column(name = "api_id", length = 50)
    private String apiId;

    @Column(name = "section", length = 50)
    private String section;

    @Column(name = "seq")
    private Integer seq;

    @Column(name = "item_nm_en", length = 100)
    private String itemNmEn;

    @Column(name = "item_nm_ko", length = 100)
    private String itemNmKo;

    @Column(name = "is_required", length = 1, columnDefinition = "char(1)")
    private String isRequired;

    @Column(name = "data_type", length = 20)
    private String dataType;

    @Column(name = "data_len")
    private Integer dataLen;

    @Column(name = "item_desc", columnDefinition = "TEXT")
    private String itemDesc;

    @Column(name = "reg_dt")
    private LocalDateTime regDt;
}