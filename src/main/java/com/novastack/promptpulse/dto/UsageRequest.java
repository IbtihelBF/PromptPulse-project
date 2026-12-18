package com.novastack.promptpulse.dto;
public record UsageRequest( Long engineerId, Long modelId, Long inputTokens, Long outputTokens, String purpose) {}