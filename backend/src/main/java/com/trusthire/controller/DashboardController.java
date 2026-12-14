package com.trusthire.controller;

import com.trusthire.dto.DashboardSummaryResponse;
import com.trusthire.service.AdminModerationService;
import com.trusthire.service.NlpWorkerClient;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class DashboardController {

    private final AdminModerationService adminService;
    private final NlpWorkerClient nlpClient;

    public DashboardController(AdminModerationService adminService, NlpWorkerClient nlpClient) {
        this.adminService = adminService;
        this.nlpClient = nlpClient;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "UP",
                "service", "trusthire-backend",
                "nlpWorkerOnline", nlpClient.isOnline()
        );
    }

    @GetMapping("/dashboard")
    public DashboardSummaryResponse summary() {
        return adminService.getDashboardSummary();
    }

    @GetMapping("/intel/metrics")
    public Object modelMetrics() {
        return nlpClient.getModelMetrics();
    }

    @GetMapping("/intel/status")
    public Object threatIntelStatus() {
        return nlpClient.getThreatIntelStatus();
    }

    @RestControllerAdvice
    public static class ApiExceptionHandler {
        @ExceptionHandler(IllegalArgumentException.class)
        @ResponseStatus(HttpStatus.BAD_REQUEST)
        public Map<String, String> handleBadRequest(IllegalArgumentException ex) {
            return Map.of("error", ex.getMessage());
        }

        @ExceptionHandler(IllegalStateException.class)
        @ResponseStatus(HttpStatus.CONFLICT)
        public Map<String, String> handleConflict(IllegalStateException ex) {
            return Map.of("error", ex.getMessage());
        }
    }
}
