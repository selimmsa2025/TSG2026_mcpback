package com.intelligence.mcp.service;

import com.intelligence.mcp.dto.ApiMasterDto;
import com.intelligence.mcp.repository.ApiMasterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ApiMasterService {

    private final ApiMasterRepository apiMasterRepository;

    public List<ApiMasterDto> getAllApis() {
        return apiMasterRepository.findAll().stream()
                .map(api -> ApiMasterDto.builder()
                        .apiId(api.getApiId())
                        .apiNm(api.getApiNm())
                        .apiUrl(api.getApiUrl())
                        .apiMethod(api.getApiMethod())
                        .apiDesc(api.getApiDesc())
                        .resType(api.getResType())
                        .regDt(api.getRegDt())
                        .build())
                .collect(Collectors.toList());
    }
}