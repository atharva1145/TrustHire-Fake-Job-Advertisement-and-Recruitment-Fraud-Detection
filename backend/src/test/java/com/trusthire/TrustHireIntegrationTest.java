package com.trusthire;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class TrustHireIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String loginAndGetToken(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void dashboardLoadsSeededData() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalJobs", greaterThanOrEqualTo(5)))
                .andExpect(jsonPath("$.recentJobs", not(empty())));
    }

    @Test
    void rbacEnforcedOnAdminEndpointsAndReportDeduplication() throws Exception {
        String fraudPayload = """
                {
                  "title": "Urgent Remote Data Entry - Immediate Joining",
                  "companyName": "FastTrack Staffing",
                  "companyWebsite": "",
                  "companyProfile": "",
                  "description": "No interview required! Pay Rs 1500 registration fee and contact HR on WhatsApp at http://pay-registration-fee.top/apply",
                  "requirements": "No experience needed.",
                  "benefits": "Daily payout",
                  "salaryMin": 90000,
                  "salaryMax": 130000,
                  "salaryCurrency": "USD",
                  "salaryPeriod": "YEAR",
                  "employmentType": "Part-time",
                  "experienceLevel": "Entry level",
                  "location": "Remote",
                  "telecommuting": true,
                  "hasCompanyLogo": false,
                  "applicationUrl": "http://pay-registration-fee.top/apply",
                  "recruiterEmail": "scammer@mailinator.com",
                  "recruiterName": "Fake HR"
                }
                """;

        MvcResult createRes = mockMvc.perform(post("/api/jobs/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fraudPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.overallRiskScore", greaterThanOrEqualTo(80)))
                .andExpect(jsonPath("$.riskLevel", is("CRITICAL")))
                .andExpect(jsonPath("$.moderationStatus", is("UNDER_REVIEW")))
                .andReturn();

        JsonNode created = objectMapper.readTree(createRes.getResponse().getContentAsString());
        long jobId = created.get("id").asLong();

        // First community report succeeds
        String reportPayload = """
                {
                  "reporterAlias": "student_verifier",
                  "reasonCategory": "REGISTRATION_FEE",
                  "details": "Requested UPI fee for portal activation.",
                  "evidenceUrl": "http://pay-registration-fee.top/apply"
                }
                """;
        mockMvc.perform(post("/api/jobs/" + jobId + "/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reportPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.communityReportCount", is(1)));

        // Duplicate report by same alias is rejected with 409 Conflict
        mockMvc.perform(post("/api/jobs/" + jobId + "/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reportPayload))
                .andExpect(status().isConflict());

        // Unauthenticated admin decision -> 401
        String modPayload = """
                {
                  "adminActor": "moderator_alice",
                  "newStatus": "CONFIRMED_FRAUD",
                  "notes": "Verified fee scam and malicious URL."
                }
                """;
        mockMvc.perform(post("/api/admin/jobs/" + jobId + "/decision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(modPayload))
                .andExpect(status().isUnauthorized());

        // Student token on admin endpoint -> 403
        String studentToken = loginAndGetToken("student", "TrustHireStudent!2026");
        mockMvc.perform(post("/api/admin/jobs/" + jobId + "/decision")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(modPayload))
                .andExpect(status().isForbidden());

        // Admin token succeeds
        String adminToken = loginAndGetToken("admin", "TrustHireAdmin!2026");
        mockMvc.perform(post("/api/admin/jobs/" + jobId + "/decision")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(modPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moderationStatus", is("CONFIRMED_FRAUD")))
                .andExpect(jsonPath("$.moderationHistory[0].adminActor", is("moderator_alice")));
    }

    @Test
    void recruiterVerificationChallengeRequiresAdminAuth() throws Exception {
        String jobPayload = """
                {
                  "title": "Software Engineer I",
                  "companyName": "BluePeak Robotics",
                  "companyWebsite": "https://bluepeak.io",
                  "companyProfile": "BluePeak Robotics engineers autonomous warehouse fulfillment systems globally.",
                  "description": "Build Go and Java services for warehouse robotics orchestration. Standard technical interview rounds.",
                  "requirements": "BS in CS, 1+ year backend experience.",
                  "salaryMin": 80000,
                  "salaryMax": 100000,
                  "salaryCurrency": "USD",
                  "salaryPeriod": "YEAR",
                  "employmentType": "Full-time",
                  "experienceLevel": "Entry level",
                  "location": "Austin, TX",
                  "telecommuting": false,
                  "hasCompanyLogo": true,
                  "applicationUrl": "https://bluepeak.io/careers/swe1",
                  "recruiterEmail": "recruiting@bluepeak.io",
                  "recruiterName": "Jordan Lee",
                  "recruiterProfileUrl": "https://www.linkedin.com/in/jordan-lee-hr"
                }
                """;
        mockMvc.perform(post("/api/jobs/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jobPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.overallRiskScore", lessThan(35)));

        MvcResult recList = mockMvc.perform(get("/api/recruiters")).andExpect(status().isOk()).andReturn();
        JsonNode arr = objectMapper.readTree(recList.getResponse().getContentAsString());
        long recId = -1;
        for (JsonNode r : arr) {
            if ("recruiting@bluepeak.io".equals(r.get("email").asText())) {
                recId = r.get("id").asLong();
            }
        }
        assert recId > 0;

        String adminToken = loginAndGetToken("admin", "TrustHireAdmin!2026");

        MvcResult chal = mockMvc.perform(post("/api/recruiters/" + recId + "/challenge")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus", is("PENDING_CHALLENGE")))
                .andReturn();
        String token = objectMapper.readTree(chal.getResponse().getContentAsString()).get("challengeToken").asText();

        mockMvc.perform(post("/api/recruiters/" + recId + "/verify")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + token + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus", is("VERIFIED")));
    }
}
