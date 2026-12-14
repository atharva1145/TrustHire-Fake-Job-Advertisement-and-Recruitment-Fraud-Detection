package com.trusthire.service;

import com.trusthire.dto.JobSubmissionRequest;
import com.trusthire.dto.NlpAnalysisResponse;
import java.net.URI;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

@Service
public class NlpWorkerClient {

    private static final Logger log = LoggerFactory.getLogger(NlpWorkerClient.class);
    private static final Pattern URL_PATTERN = Pattern.compile("https?://[^\\s<>\"')\\]]+", Pattern.CASE_INSENSITIVE);
    private static final Set<String> DISPOSABLE_DOMAINS = Set.of(
            "mailinator.com", "tempmail.com", "guerrillamail.com", "yopmail.com", "10minutemail.com"
    );
    private static final Set<String> FREE_WEBMAIL = Set.of(
            "gmail.com", "yahoo.com", "outlook.com", "hotmail.com", "protonmail.com", "rediffmail.com"
    );
    private static final Set<String> SUSPICIOUS_TLDS = Set.of("xyz", "top", "click", "tk", "buzz", "loan", "work");

    private final RestClient nlpRestClient;

    public NlpWorkerClient(RestClient nlpRestClient) {
        this.nlpRestClient = nlpRestClient;
    }

    public boolean isOnline() {
        try {
            Map<?, ?> res = nlpRestClient.get().uri("/health").retrieve().body(Map.class);
            return res != null && "UP".equals(res.get("status"));
        } catch (Exception ex) {
            return false;
        }
    }

    public Object getModelMetrics() {
        try {
            return nlpRestClient.get().uri("/model/metrics").retrieve().body(Object.class);
        } catch (Exception ex) {
            return Map.of("status", "OFFLINE", "message", "NLP worker unreachable: " + ex.getMessage());
        }
    }

    public Object getThreatIntelStatus() {
        try {
            return nlpRestClient.get().uri("/threat-intel/status").retrieve().body(Object.class);
        } catch (Exception ex) {
            return Map.of("status", "OFFLINE", "message", "Threat intel worker unreachable");
        }
    }

    public Object syncThreatIntel() {
        try {
            return nlpRestClient.post().uri("/threat-intel/sync").retrieve().body(Object.class);
        } catch (Exception ex) {
            return Map.of("status", "ERROR", "message", ex.getMessage());
        }
    }

    public NlpAnalysisResponse.UrlCheck checkSingleUrl(String url, String companyName, String companyWebsite) {
        try {
            Map<String, String> payload = Map.of(
                    "url", url,
                    "company_name", safe(companyName),
                    "company_website", safe(companyWebsite)
            );
            NlpAnalysisResponse.UrlCheck res = nlpRestClient.post()
                    .uri("/analyze-url")
                    .body(payload)
                    .retrieve()
                    .body(NlpAnalysisResponse.UrlCheck.class);
            if (res != null) {
                return res;
            }
        } catch (Exception ex) {
            log.warn("NLP worker /analyze-url fallback for {}: {}", url, ex.getMessage());
        }
        return fallbackCheckUrl(url);
    }

    public NlpAnalysisResponse analyzeJob(JobSubmissionRequest req) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("title", req.title());
            payload.put("company_name", safe(req.companyName()));
            payload.put("company_website", safe(req.companyWebsite()));
            payload.put("company_profile", safe(req.companyProfile()));
            payload.put("description", req.description());
            payload.put("requirements", safe(req.requirements()));
            payload.put("benefits", safe(req.benefits()));
            payload.put("salary_min", req.salaryMin());
            payload.put("salary_max", req.salaryMax());
            payload.put("salary_currency", req.salaryCurrency() != null ? req.salaryCurrency() : "USD");
            payload.put("salary_period", req.salaryPeriod() != null ? req.salaryPeriod() : "YEAR");
            payload.put("employment_type", safe(req.employmentType()));
            payload.put("experience_level", safe(req.experienceLevel()));
            payload.put("location", safe(req.location()));
            payload.put("telecommuting", req.telecommuting());
            payload.put("has_company_logo", req.hasCompanyLogo());
            payload.put("application_url", safe(req.applicationUrl()));
            payload.put("recruiter_email", safe(req.recruiterEmail()));
            payload.put("recruiter_name", safe(req.recruiterName()));
            payload.put("recruiter_phone", safe(req.recruiterPhone()));
            payload.put("recruiter_profile_url", safe(req.recruiterProfileUrl()));

            NlpAnalysisResponse res = nlpRestClient.post()
                    .uri("/analyze")
                    .body(payload)
                    .retrieve()
                    .body(NlpAnalysisResponse.class);
            if (res != null) {
                return res;
            }
        } catch (Exception ex) {
            log.warn("NLP worker /analyze unreachable ({}), using deterministic fallback analyzer.", ex.getMessage());
        }
        return fallbackAnalyze(req);
    }

    /**
     * Deterministic fallback when Python NLP worker is offline (e.g. unit tests or degraded mode).
     */
    private NlpAnalysisResponse fallbackAnalyze(JobSubmissionRequest req) {
        String full = (safe(req.title()) + " " + safe(req.companyProfile()) + " " + safe(req.description()) + " "
                + safe(req.requirements()) + " " + safe(req.benefits())).toLowerCase();

        List<NlpAnalysisResponse.NlpSignal> signals = new ArrayList<>();
        List<String> highlights = new ArrayList<>();
        int lingScore = 0;

        if (full.contains("registration fee") || full.contains("security deposit") || full.contains("activation fee")
                || full.contains("training fee") || full.contains("processing fee")) {
            lingScore += 45;
            highlights.add("registration/deposit fee");
            signals.add(new NlpAnalysisResponse.NlpSignal(
                    "REGISTRATION_FEE_REQUEST", "LINGUISTIC", "CRITICAL", 45,
                    "Upfront registration or deposit fee requested",
                    "Fallback linguistic scanner detected fee solicitation terms.",
                    List.of("registration fee")
            ));
        }
        if (full.contains("whatsapp") || full.contains("telegram") || full.contains("t.me/") || full.contains("wa.me/")) {
            lingScore += 25;
            highlights.add("WhatsApp/Telegram");
            signals.add(new NlpAnalysisResponse.NlpSignal(
                    "OFF_PLATFORM_INTERVIEW", "LINGUISTIC", "HIGH", 25,
                    "Off-platform messaging channel referenced",
                    "Fallback linguistic scanner detected WhatsApp/Telegram interview channel.",
                    List.of("whatsapp/telegram")
            ));
        }
        if (full.contains("no interview") || full.contains("instant joining") || full.contains("urgent hiring")) {
            lingScore += 20;
            highlights.add("no interview / urgent");
            signals.add(new NlpAnalysisResponse.NlpSignal(
                    "URGENCY_AND_BYPASS_INTERVIEW", "LINGUISTIC", "HIGH", 20,
                    "Urgency or no-interview direct offer claim",
                    "Fallback linguistic scanner detected urgency/bypass phrasing.",
                    List.of("no interview")
            ));
        }
        if (safe(req.companyProfile()).trim().length() < 20) {
            lingScore += 12;
            signals.add(new NlpAnalysisResponse.NlpSignal(
                    "MISSING_COMPANY_PROFILE", "COMPANY", "MEDIUM", 12,
                    "Missing company profile description",
                    "No detailed company background supplied.",
                    List.of()
            ));
        }
        lingScore = Math.min(100, lingScore);
        double prob = Math.min(0.98, Math.max(0.08, lingScore / 100.0));
        int nlpScore = (int) Math.round(prob * 100);

        List<String> urls = new ArrayList<>();
        if (req.applicationUrl() != null && !req.applicationUrl().isBlank()) {
            urls.add(req.applicationUrl().trim());
        }
        Matcher m = URL_PATTERN.matcher(safe(req.description()) + " " + safe(req.requirements()));
        while (m.find()) {
            String u = m.group();
            if (!urls.contains(u)) urls.add(u);
        }
        List<NlpAnalysisResponse.UrlCheck> urlChecks = urls.stream().map(this::fallbackCheckUrl).toList();
        int urlScore = urlChecks.stream().mapToInt(NlpAnalysisResponse.UrlCheck::riskScore).max().orElse(0);

        NlpAnalysisResponse.DomainIntel domainIntel = null;
        if (req.recruiterEmail() != null && req.recruiterEmail().contains("@")) {
            String dom = req.recruiterEmail().substring(req.recruiterEmail().indexOf('@') + 1).toLowerCase();
            domainIntel = new NlpAnalysisResponse.DomainIntel(
                    dom, DISPOSABLE_DOMAINS.contains(dom), FREE_WEBMAIL.contains(dom), null, null, null, null, null, List.of()
            );
        }

        return new NlpAnalysisResponse(
                prob,
                nlpScore,
                lingScore,
                urlScore,
                "In-Process Fallback Scanner (NLP Worker Offline)",
                signals,
                highlights,
                new NlpAnalysisResponse.SalaryAnalysis(false, 0, req.salaryMin(), req.salaryMax(), "Fallback salary check"),
                urlChecks,
                domainIntel,
                urls,
                highlights
        );
    }

    private NlpAnalysisResponse.UrlCheck fallbackCheckUrl(String rawUrl) {
        String normalized = rawUrl.startsWith("http") ? rawUrl : "https://" + rawUrl;
        String host = "";
        try {
            host = Optional.ofNullable(URI.create(normalized).getHost()).orElse("").toLowerCase();
        } catch (Exception ignored) {}
        int score = 0;
        List<String> flags = new ArrayList<>();
        boolean phish = host.contains("phishtest.trusthire.local") || host.contains("careers-verify-bonus.xyz")
                || host.contains("google-hr-onboarding.click");
        boolean urlhaus = host.contains("urlhaus-test.trusthire.local") || host.contains("pay-registration-fee.top");
        if (phish) {
            score += 90;
            flags.add("PhishTank controlled indicator match");
        }
        if (urlhaus) {
            score += 90;
            flags.add("URLhaus controlled indicator match");
        }
        int dotIdx = host.lastIndexOf('.');
        String tld = dotIdx >= 0 ? host.substring(dotIdx + 1) : "";
        if (SUSPICIOUS_TLDS.contains(tld)) {
            score += 30;
            flags.add("Suspicious TLD ." + tld);
        }
        score = Math.min(100, score);
        String verdict = (phish || urlhaus || score >= 70) ? "MALICIOUS" : (score >= 30 ? "SUSPICIOUS" : "SAFE");
        return new NlpAnalysisResponse.UrlCheck(rawUrl, host, score, verdict, urlhaus, phish, null, flags,
                phish ? "PhishTank Fallback" : (urlhaus ? "URLhaus Fallback" : null));
    }

    public Map<String, Object> importJobFromUrl(String url) {
        return nlpRestClient.post()
                .uri("/import-url")
                .body(Map.of("url", url))
                .retrieve()
                .body(Map.class);
    }

    public Map<String, Object> analyzeOfferPdf(String filename, byte[] pdfBytes, String companyName, String recruiterEmail) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(pdfBytes) {
            @Override
            public String getFilename() {
                return filename;
            }
        });
        body.add("company_name", safe(companyName));
        body.add("recruiter_email", safe(recruiterEmail));
        return nlpRestClient.post()
                .uri("/analyze-pdf")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(Map.class);
    }

    private static String safe(String v) {
        return v == null ? "" : v;
    }
}
