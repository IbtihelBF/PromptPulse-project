package com.novastack.promptpulse.dto;

public record EngineerResponse( Long id, String fullName, String team, Long monthlyTokenLimit, boolean active) {}