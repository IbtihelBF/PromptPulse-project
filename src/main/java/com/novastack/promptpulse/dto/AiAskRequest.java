package com.novastack.promptpulse.dto;
public record AiAskRequest(
    String question,
    String conversationId
) {
}