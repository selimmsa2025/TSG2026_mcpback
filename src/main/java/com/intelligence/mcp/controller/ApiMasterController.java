package com.intelligence.mcp.controller;

import com.intelligence.mcp.dto.ApiMasterDto;
import com.intelligence.mcp.service.ApiMasterService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/apis")
@RequiredArgsConstructor
public class ApiMasterController {

    private final ApiMasterService apiMasterService;

    @GetMapping
    public List<ApiMasterDto> getAllApis() {
        return apiMasterService.getAllApis();
    }
}