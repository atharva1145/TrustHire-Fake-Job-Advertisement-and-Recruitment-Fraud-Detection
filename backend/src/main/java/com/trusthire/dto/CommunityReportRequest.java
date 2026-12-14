package com.trusthire.dto;

import jakarta.validation.constraints.NotBlank;

public record CommunityReportRequest(
        Long jobId,
        @NotBlank(message = "Reporter name or alias is required") String reporterAlias,
        @NotBlank(message = "Reason category is required") String reasonCategory,
        @NotBlank(message = "Report details are required") String details,
        String evidenceUrl
) {}
