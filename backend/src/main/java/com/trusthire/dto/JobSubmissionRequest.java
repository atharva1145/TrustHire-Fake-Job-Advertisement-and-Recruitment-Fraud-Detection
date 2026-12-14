package com.trusthire.dto;

import jakarta.validation.constraints.NotBlank;

public record JobSubmissionRequest(
        @NotBlank(message = "Job title is required") String title,
        String companyName,
        String companyWebsite,
        String companyProfile,
        String companyRegistrationNumber,
        String industry,
        @NotBlank(message = "Job description is required") String description,
        String requirements,
        String benefits,
        Double salaryMin,
        Double salaryMax,
        String salaryCurrency,
        String salaryPeriod,
        String employmentType,
        String experienceLevel,
        String location,
        boolean telecommuting,
        boolean hasCompanyLogo,
        String applicationUrl,
        String recruiterEmail,
        String recruiterName,
        String recruiterPhone,
        String recruiterProfileUrl
) {}
