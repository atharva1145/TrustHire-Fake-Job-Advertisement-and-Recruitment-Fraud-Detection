package com.trusthire.controller;

import com.trusthire.dto.JobAnalysisResponse;
import com.trusthire.dto.ModerationDecisionRequest;
import com.trusthire.service.AdminModerationService;
import com.trusthire.service.NlpWorkerClient;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminModerationService adminService;
    private final NlpWorkerClient nlpClient;

    public AdminController(AdminModerationService adminService, NlpWorkerClient nlpClient) {
        this.adminService = adminService;
        this.nlpClient = nlpClient;
    }

    @GetMapping("/queue")
    public List<JobAnalysisResponse> moderationQueue() {
        return adminService.getModerationQueue();
    }

    @PostMapping("/jobs/{jobId}/decision")
    public JobAnalysisResponse decideJob(
            @PathVariable Long jobId,
            @Valid @RequestBody ModerationDecisionRequest request
    ) {
        return adminService.decideJob(jobId, request);
    }

    @GetMapping("/audit-logs")
    public List<Map<String, Object>> auditLogs() {
        return adminService.getAuditLogs();
    }

    @PostMapping("/threat-intel/sync")
    public Object syncThreatIntel() {
        return nlpClient.syncThreatIntel();
    }
}
