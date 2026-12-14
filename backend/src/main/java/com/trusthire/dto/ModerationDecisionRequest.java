package com.trusthire.dto;

import jakarta.validation.constraints.NotBlank;

public record ModerationDecisionRequest(
        @NotBlank(message = "Admin actor is required") String adminActor,
        @NotBlank(message = "New status is required") String newStatus,
        @NotBlank(message = "Moderation notes are required") String notes
) {}
