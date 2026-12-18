package com.novastack.promptpulse.dto;
import java.time.LocalDateTime;
public record UsageResponse(Long id, Long engineerId, String engineerName, Long modelId, String modelName,Long inputTokens, Long outputTokens, String purpose, LocalDateTime usedAt) {}