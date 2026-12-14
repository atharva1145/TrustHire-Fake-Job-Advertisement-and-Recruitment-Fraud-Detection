package com.trusthire.service;

import com.trusthire.dto.CommunityReportRequest;
import com.trusthire.dto.JobAnalysisResponse;
import com.trusthire.dto.JobSubmissionRequest;
import com.trusthire.dto.ModerationDecisionRequest;
import com.trusthire.entity.Company;
import com.trusthire.entity.Recruiter;
import com.trusthire.entity.UserAccount;
import com.trusthire.repository.CompanyRepository;
import com.trusthire.repository.JobPostingRepository;
import com.trusthire.repository.RecruiterRepository;
import com.trusthire.repository.UserAccountRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements CommandLineRunner {

    private final CompanyRepository companyRepo;
    private final RecruiterRepository recruiterRepo;
    private final JobPostingRepository jobRepo;
    private final UserAccountRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final JobVerificationService jobVerificationService;
    private final CommunityReportService reportService;
    private final AdminModerationService adminService;

    public DataSeeder(
            CompanyRepository companyRepo,
            RecruiterRepository recruiterRepo,
            JobPostingRepository jobRepo,
            UserAccountRepository userRepo,
            PasswordEncoder passwordEncoder,
            JobVerificationService jobVerificationService,
            CommunityReportService reportService,
            AdminModerationService adminService
    ) {
        this.companyRepo = companyRepo;
        this.recruiterRepo = recruiterRepo;
        this.jobRepo = jobRepo;
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
        this.jobVerificationService = jobVerificationService;
        this.reportService = reportService;
        this.adminService = adminService;
    }

    @Override
    public void run(String... args) {
        if (userRepo.count() == 0) {
            UserAccount admin = new UserAccount();
            admin.setUsername("admin");
            admin.setPasswordHash(passwordEncoder.encode("TrustHireAdmin!2026"));
            admin.setRole("ADMIN");
            userRepo.save(admin);

            UserAccount student = new UserAccount();
            student.setUsername("student");
            student.setPasswordHash(passwordEncoder.encode("TrustHireStudent!2026"));
            student.setRole("STUDENT");
            userRepo.save(student);
        }

        if (jobRepo.count() > 0) {
            return;
        }

        // Seed verified companies
        Company acme = new Company();
        acme.setName("Acme Cloud Systems");
        acme.setOfficialDomain("acmecloud.io");
        acme.setWebsiteUrl("https://acmecloud.io");
        acme.setRegistrationNumber("CIN-U72900KA2018PTC110234");
        acme.setIndustry("Enterprise Cloud Software");
        acme.setProfileDescription("Acme Cloud Systems builds enterprise observability software for distributed engineering teams.");
        acme.setVerificationStatus("VERIFIED");
        acme.setDomainAgeDays(2450);
        acme = companyRepo.save(acme);

        Company northstar = new Company();
        northstar.setName("Northstar FinTech");
        northstar.setOfficialDomain("northstarfintech.com");
        northstar.setWebsiteUrl("https://northstarfintech.com");
        northstar.setRegistrationNumber("REG-US-DE-8841290");
        northstar.setIndustry("Financial Technology");
        northstar.setProfileDescription("Northstar FinTech is a regulated payment infrastructure provider enabling merchant settlements.");
        northstar.setVerificationStatus("VERIFIED");
        northstar.setDomainAgeDays(1920);
        northstar = companyRepo.save(northstar);

        // Seed verified recruiter
        Recruiter r1 = new Recruiter();
        r1.setFullName("Priya Nair");
        r1.setEmail("priya.nair@acmecloud.io");
        r1.setEmailDomain("acmecloud.io");
        r1.setPhone("+91-80-4012-9900");
        r1.setProfileUrl("https://www.linkedin.com/in/priya-nair-talent");
        r1.setCompany(acme);
        r1.setVerificationStatus("VERIFIED");
        recruiterRepo.save(r1);

        // 1. Legitimate Job (LOW risk)
        JobAnalysisResponse legit = jobVerificationService.submitAndAnalyze(new JobSubmissionRequest(
                "Junior Backend Engineer (Java / Spring Boot)",
                "Acme Cloud Systems",
                "https://acmecloud.io",
                "Acme Cloud Systems builds enterprise observability software for distributed engineering teams since 2018 with SOC2 certification.",
                "CIN-U72900KA2018PTC110234",
                "Enterprise Cloud Software",
                "Develop REST microservices using Java 21, Spring Boot, and PostgreSQL. Participate in code reviews, write JUnit integration tests, and collaborate with product engineers. Never pay any fee during our recruitment process.",
                "Bachelor's degree in Computer Science or equivalent internship experience. Strong fundamentals in Java, SQL, and Git.",
                "Comprehensive medical insurance, PF match, annual learning stipend, hybrid work schedule.",
                65000.0, 85000.0, "USD", "YEAR", "Full-time", "Entry level", "Bengaluru, KA, IN",
                false, true,
                "https://acmecloud.io/careers/junior-backend-engineer",
                "priya.nair@acmecloud.io", "Priya Nair", "+91-80-4012-9900",
                "https://www.linkedin.com/in/priya-nair-talent"
        ));
        adminService.decideJob(legit.id(), new ModerationDecisionRequest(
                "trusthire-admin", "VERIFIED_SAFE", "Verified corporate domain, recruiter profile, and standard technical hiring flow."
        ));

        // 2. Registration Fee + WhatsApp Scam (CRITICAL risk)
        JobAnalysisResponse feeScam = jobVerificationService.submitAndAnalyze(new JobSubmissionRequest(
                "Urgent Remote Data Entry Executive - Daily Payout",
                "Global Tech Staffing Desk",
                "",
                "",
                null,
                "Staffing and Recruiting",
                "URGENT HIRING - NO INTERVIEW! Work 2 hours daily from home typing PDF forms! Guaranteed Rs 45,000 weekly payout. Applicants must pay a refundable registration fee of Rs 1,499 for portal activation before receiving assignment files. Contact HR Manager on WhatsApp immediately at http://pay-registration-fee.top/apply",
                "Smartphone or laptop only. No experience needed. Pay refundable security deposit via UPI today.",
                "Daily bank transfer, instant joining bonus.",
                85000.0, 140000.0, "USD", "YEAR", "Part-time", "Entry level", "Work From Home - All Cities",
                true, false,
                "http://pay-registration-fee.top/apply",
                "hr.desk.fast@mailinator.com", "Rahul Sharma (HR)", "+91-90000-11223", ""
        ));
        reportService.submitReport(feeScam.id(), new CommunityReportRequest(
                feeScam.id(), "ananya_cs25", "REGISTRATION_FEE",
                "Asked me to transfer Rs 1,499 via UPI for an ID badge and portal activation before sending any offer details.",
                "http://pay-registration-fee.top/apply"
        ));
        adminService.decideJob(feeScam.id(), new ModerationDecisionRequest(
                "trusthire-admin", "CONFIRMED_FRAUD", "Confirmed upfront registration fee scam with URLhaus dropper link and disposable recruiter email."
        ));

        // 3. Brand Impersonation + PhishTank URL Scam (CRITICAL risk)
        JobAnalysisResponse phishScam = jobVerificationService.submitAndAnalyze(new JobSubmissionRequest(
                "Google Remote Internship Program - Guaranteed Stipend $4000/mo",
                "Google",
                "https://google-hr-onboarding.click",
                "",
                null,
                "Internet",
                "Congratulations! Direct selection with no coding interview required. Submit Aadhaar/SSN, bank account number, and pay $25 certificate processing fee at https://google-hr-onboarding.click/verify before midnight tonight.",
                "Any final-year student. Fast action required within 24 hours.",
                "Guaranteed PPO, free MacBook kit, $4000 monthly stipend.",
                48000.0, 60000.0, "USD", "YEAR", "Internship", "Internship", "Remote / Anywhere",
                true, false,
                "https://google-hr-onboarding.click/verify",
                "careers.google.desk@gmail.com", "Google HR Onboarding", "", ""
        ));
        reportService.submitReport(phishScam.id(), new CommunityReportRequest(
                phishScam.id(), "dev_student_26", "PHISHING_URL",
                "Fake Google internship portal asking for bank account details and $25 certificate fee.",
                "https://google-hr-onboarding.click/verify"
        ));

        // 4. Medium/High Ambiguous Startup Listing (needs verification)
        jobVerificationService.submitAndAnalyze(new JobSubmissionRequest(
                "Growth Marketing Associate (Remote)",
                "Velox Digital Media",
                "https://veloxmedia.example.com",
                "Velox Digital Media helps SaaS startups scale organic acquisition.",
                null,
                "Marketing",
                "Manage social media campaigns, run A/B landing page tests, and coordinate influencer partnerships. Initial screening call via Zoom or WhatsApp.",
                "1+ year in digital marketing, familiarity with analytics tools.",
                "Flexible remote hours, performance bonus.",
                40000.0, 55000.0, "USD", "YEAR", "Full-time", "Associate", "Remote - US",
                true, false,
                "https://bit.ly/velox-apply-now",
                "hiring.velox@gmail.com", "Alex Rivera", "", ""
        ));

        // 5. Legitimate FinTech Analyst
        jobVerificationService.submitAndAnalyze(new JobSubmissionRequest(
                "Data Analyst Intern - Risk & Payments",
                "Northstar FinTech",
                "https://northstarfintech.com",
                "Northstar FinTech is a regulated payment infrastructure provider enabling merchant settlements across 14 markets.",
                "REG-US-DE-8841290",
                "Financial Technology",
                "Analyze transaction reconciliation datasets using SQL and Python. Build Looker dashboards for operations leads and shadow senior risk engineers. Standard 2-round interview via official company portal.",
                "Pursuing BS/MS in Data Science, CS, or Statistics. Proficiency in SQL and pandas.",
                "Paid internship ($32/hr), mentorship, return-offer consideration.",
                28.0, 34.0, "USD", "HOUR", "Internship", "Internship", "Austin, TX, US",
                false, true,
                "https://northstarfintech.com/careers/data-analyst-intern",
                "university@northstarfintech.com", "Marcus Chen", "+1-512-555-0194",
                "https://www.linkedin.com/in/marcus-chen-fintech"
        ));
    }
}
