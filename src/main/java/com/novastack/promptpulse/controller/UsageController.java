package com.novastack.promptpulse.controller;

import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.novastack.promptpulse.dto.UsageRequest;
import com.novastack.promptpulse.dto.UsageResponse;
import com.novastack.promptpulse.model.UsageLog;
import com.novastack.promptpulse.service.UsageService;

@RestController
@RequestMapping("/api/usages")
public class UsageController {
    private final UsageService usageService;
    public UsageController(UsageService usageService) {
        this.usageService = usageService;
    }

    @GetMapping
    public List<UsageResponse> getAllUsages() {
        return usageService.getAllUsages();
    }

    @PostMapping
    public ResponseEntity<UsageResponse> createUsage( @RequestBody UsageRequest request) {
        UsageLog saved = usageService.recordUsage(
                request.engineerId(),
                request.modelId(),
                request.inputTokens(),
                request.outputTokens(),
                request.purpose()
        );

        UsageResponse response = new UsageResponse(
                saved.getId(),
                saved.getEngineer().getId(),
                saved.getEngineer().getFullName(),
                saved.getModel().getId(),
                saved.getModel().getModelName(),
                saved.getInputTokens(),
                saved.getOutputTokens(),
                saved.getPurpose(),
                saved.getUsedAt()
        );

        return ResponseEntity
                .created(URI.create("/api/usages/" + saved.getId()))
                .body(response);
    }
}