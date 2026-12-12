package com.charbot.lms.dto;

import jakarta.validation.constraints.NotBlank;

public record ChatRequest(String conversationId, @NotBlank String modelId, @NotBlank String message, boolean regenerate) {}
