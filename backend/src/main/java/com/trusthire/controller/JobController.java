package com.trusthire.controller;

import com.trusthire.dto.JobAnalysisResponse;
import com.trusthire.dto.JobSubmissionRequest;
import com.trusthire.service.JobVerificationService;
import com.trusthire.service.NlpWorkerClient;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

    private final JobVerificationService jobVerificationService;
    private final NlpWorkerClient nlpClient;

    public JobController(JobVerificationService jobVerificationService, NlpWorkerClient nlpClient) {
        this.jobVerificationService = jobVerificationService;
        this.nlpClient = nlpClient;
    }

    @PostMapping("/analyze")
    @ResponseStatus(HttpStatus.CREATED)
    public JobAnalysisResponse analyzeAndSave(@Valid @RequestBody JobSubmissionRequest request) {
        return jobVerificationService.submitAndAnalyze(request);
    }

    @GetMapping
    public List<JobAnalysisResponse> listJobs(
            @RequestParam(required = false) String riskLevel,
            @RequestParam(required = false) String moderationStatus
    ) {
        return jobVerificationService.listJobs(riskLevel, moderationStatus);
    }

    @GetMapping("/{id}")
    public JobAnalysisResponse getJob(@PathVariable Long id) {
        return jobVerificationService.getJob(id);
    }

    @PostMapping("/{id}/reanalyze")
    public JobAnalysisResponse reanalyzeJob(@PathVariable Long id) {
        return jobVerificationService.recalculateJob(id);
    }

    @PostMapping("/import-url")
    public Map<String, Object> importFromUrl(@RequestBody Map<String, String> body) {
        String url = body.getOrDefault("url", "").trim();
        if (url.isBlank()) {
            throw new IllegalArgumentException("url is required");
        }
        return nlpClient.importJobFromUrl(url);
    }

    @PostMapping("/analyze-pdf")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> analyzeOfferPdf(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "companyName", required = false, defaultValue = "") String companyName,
            @RequestParam(value = "recruiterEmail", required = false, defaultValue = "") String recruiterEmail
    ) throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded PDF file is empty");
        }
        Map<String, Object> pdfScan = nlpClient.analyzeOfferPdf(
                file.getOriginalFilename() != null ? file.getOriginalFilename() : "offer.pdf",
                file.getBytes(),
                companyName,
                recruiterEmail
        );
        String title = String.valueOf(pdfScan.getOrDefault("extracted_title", "Uploaded Offer Letter PDF"));
        String preview = String.valueOf(pdfScan.getOrDefault("extracted_text_preview", ""));
        @SuppressWarnings("unchecked")
        List<String> emails = (List<String>) pdfScan.getOrDefault("extracted_emails", List.of());
        String resolvedEmail = !recruiterEmail.isBlank() ? recruiterEmail : (emails.isEmpty() ? "" : emails.get(0));

        JobAnalysisResponse saved = jobVerificationService.submitAndAnalyze(new JobSubmissionRequest(
                "[PDF Offer Scan] " + title,
                companyName,
                "",
                "",
                null,
                "Offer Letter Scan",
                preview.isBlank() ? "Offer letter PDF scanned." : preview,
                "",
                "",
                null, null, "USD", "YEAR", "Full-time", "Entry level", "Unspecified",
                false, false, "", resolvedEmail, "", "", ""
        ));
        return Map.of("pdfScan", pdfScan, "jobAnalysis", saved);
    }
}
