package com.trusthire.controller;

import com.trusthire.dto.CommunityReportRequest;
import com.trusthire.dto.JobAnalysisResponse;
import com.trusthire.entity.CommunityReport;
import com.trusthire.service.CommunityReportService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ReportController {

    private final CommunityReportService reportService;

    public ReportController(CommunityReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping("/jobs/{jobId}/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public JobAnalysisResponse reportJob(
            @PathVariable Long jobId,
            @Valid @RequestBody CommunityReportRequest request
    ) {
        return reportService.submitReport(jobId, request);
    }

    @PostMapping("/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public JobAnalysisResponse submitReportDirect(@Valid @RequestBody CommunityReportRequest request) {
        if (request.jobId() == null) {
            throw new IllegalArgumentException("jobId is required");
        }
        return reportService.submitReport(request.jobId(), request);
    }

    @GetMapping("/reports")
    public List<JobAnalysisResponse.CommunityReportView> listAllReports() {
        return reportService.listAllReports();
    }

    @PostMapping("/reports/{reportId}/upvote")
    public Map<String, Object> upvote(@PathVariable Long reportId) {
        CommunityReport updated = reportService.upvoteReport(reportId);
        return Map.of("id", updated.getId(), "upvotes", updated.getUpvotes());
    }
}
