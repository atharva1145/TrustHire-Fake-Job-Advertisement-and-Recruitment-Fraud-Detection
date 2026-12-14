"""
Dataset loader and synthetic EMSCAD-compatible generator for TrustHire NLP Worker.

Supports:
1. Real Employment Scam Aegean Dataset (EMSCAD) CSV (`data/raw/fake_job_postings.csv`) if provided.
2. Synthetic legitimate and fraudulent job advertisements matching EMSCAD schema so the
   classifier trains cleanly out-of-the-box without requiring manual Kaggle downloads.
"""

from __future__ import annotations

import csv
import random
from pathlib import Path
from typing import Dict, List, Tuple

import pandas as pd

DATA_DIR = Path(__file__).resolve().parent
RAW_EMSCAD_PATH = DATA_DIR / "raw" / "fake_job_postings.csv"
SYNTHETIC_PATH = DATA_DIR / "synthetic_emscad_jobs.csv"

LEGITIMATE_COMPANIES = [
    ("Acme Cloud Systems", "Acme Cloud Systems builds enterprise observability software for distributed engineering teams. Founded in 2018 in Bengaluru and Austin, we serve 400+ B2B customers with SOC2-certified infrastructure."),
    ("Northstar FinTech", "Northstar FinTech is a regulated payment infrastructure provider enabling merchant settlements and automated reconciliation across 14 markets."),
    ("Verdant Health Labs", "Verdant Health Labs develops diagnostic workflow platforms used by accredited hospital networks and clinical laboratories."),
    ("BluePeak Robotics", "BluePeak Robotics engineers autonomous warehouse fulfillment systems and fleet orchestration software."),
    ("Horizon Retail Tech", "Horizon Retail Tech operates omnichannel supply chain analytics and inventory forecasting tools for mid-market retailers."),
    ("CivicData Analytics", "CivicData Analytics partners with public sector agencies to modernize transit scheduling and open-data portals."),
]

LEGITIMATE_ROLES = [
    (
        "Junior Backend Engineer (Java / Spring Boot)",
        "Engineering",
        "45000-75000",
        "Develop REST microservices using Java 21, Spring Boot, and PostgreSQL. Participate in code reviews, write JUnit integration tests, and collaborate with product engineers in two-week sprints.",
        "Bachelor's degree in Computer Science or equivalent internship experience. Familiarity with Java, SQL, Git, and HTTP APIs.",
        "Health insurance, paid time off, learning stipend, hybrid work schedule.",
        "Full-time",
        "Entry level",
        "Information Technology",
    ),
    (
        "Data Analyst Intern",
        "Analytics",
        "18000-28000",
        "Clean and analyze product funnel datasets using SQL and Python. Build weekly Looker/Metabase dashboards and present insights to growth stakeholders.",
        "Currently enrolled in or graduated with a quantitative degree. Working knowledge of SQL, pandas, and statistical testing.",
        "Paid internship, mentorship program, return-offer eligibility.",
        "Internship",
        "Internship",
        "Computer Software",
    ),
    (
        "Frontend Engineer (React / TypeScript)",
        "Product Engineering",
        "60000-95000",
        "Build accessible React and TypeScript interfaces, maintain component library tokens, and optimize client bundle performance.",
        "1-3 years building production web apps with React, TypeScript, CSS, and automated testing (Vitest/Playwright).",
        "Comprehensive medical coverage, 401k/PF match, ergonomic home-office allowance.",
        "Full-time",
        "Associate",
        "Internet",
    ),
    (
        "QA Automation Engineer",
        "Quality Engineering",
        "50000-80000",
        "Design end-to-end API and UI test suites, triage CI regressions, and partner with release managers on deployment readiness.",
        "Experience with pytest or Selenium/Playwright, REST API validation, and CI/CD pipelines.",
        "Medical benefits, flexible hours, annual certification budget.",
        "Full-time",
        "Associate",
        "Information Technology",
    ),
    (
        "Campus Software Developer Trainee",
        "University Recruiting",
        "35000-50000",
        "Join our 12-week structured onboarding cohort working alongside senior mentors on cloud APIs, observability dashboards, and database tuning.",
        "Final-year B.Tech/MCA/B.Sc CS student with strong fundamentals in data structures, OOP, and relational databases. Two technical interviews and one HR round via official company portal.",
        "Relocation support, laptop provided by company, health insurance.",
        "Full-time",
        "Entry level",
        "Computer Software",
    ),
    (
        "Customer Operations Specialist",
        "Operations",
        "32000-45000",
        "Resolve B2B merchant onboarding tickets, verify KYC documentation through our internal CRM, and escalate technical bugs to engineering.",
        "Clear written communication, 1+ year customer support experience, familiarity with Zendesk or Jira.",
        "Paid training, health coverage, shift differential.",
        "Full-time",
        "Entry level",
        "Financial Services",
    ),
]

FRAUD_TEMPLATES = [
    # Registration fee / security deposit scams
    (
        "Urgent Remote Data Entry Executive - Daily Payout",
        "",
        "85000-140000",
        "Work 2 hours daily from home typing PDF forms! Guaranteed Rs 45,000 weekly or $85/hr! No interview required, instant joining today. Applicants must pay a refundable registration fee of Rs 1,499 for ID badge and portal activation before receiving assignment files.",
        "Smartphone or laptop only. No experience needed. Must pay refundable security deposit via UPI or gift card to confirm slot.",
        "Daily bank transfer, instant bonus, zero target.",
        "Part-time",
        "Not Applicable",
        "Staffing and Recruiting",
    ),
    (
        "Campus Placement Drive - Software Trainee (Direct Offer)",
        "Global Tech Solutions HR Desk",
        "90000-150000",
        "Congratulations! Your resume was shortlisted for direct selection without technical test. Pay Rs 2,500 training kit and background verification fee today to lock your offer letter. Contact HR manager strictly on WhatsApp +91-90000-11223.",
        "Any graduate 2024-2026 batch. Fast action required within 24 hours or slot goes to next candidate.",
        "MacBook Pro kit shipped after registration fee confirmation.",
        "Full-time",
        "Entry level",
        "Information Technology",
    ),
    # Phishing / credential & bank detail harvesting
    (
        "Work From Home Payroll Assistant - Immediate Start",
        "",
        "70000-120000",
        "Immediate hiring! Verify employee bank transfers from home. To complete onboarding, submit your Aadhaar/SSN, PAN, bank account number, and ATM PIN verification at http://careers-verify-bonus.xyz/login immediately.",
        "No skills needed. Must have active personal bank account to receive and forward client funds.",
        "Weekly commission 15%, work 1 hour per day.",
        "Contract",
        "Entry level",
        "Financial Services",
    ),
    # Telegram / WhatsApp task & crypto scams
    (
        "Part-Time Hotel Review & App Rating Specialist",
        "",
        "95000-180000",
        "Earn $300 to $800 per day liking videos and submitting merchant ratings! Join our official Telegram mentor @hr_fastcash_desk immediately. Initial refundable deposit of $50 in USDT required to unlock VIP high-commission tasks.",
        "Age 18+, Telegram account, crypto wallet or bank app. Limited 10 seats left today!",
        "Instant USDT payout, flexible 30 minutes daily.",
        "Part-time",
        "Not Applicable",
        "Marketing and Advertising",
    ),
    # Fake equipment check scam
    (
        "Remote Administrative Coordinator - $65/hr",
        "Apex Global Hiring",
        "120000-160000",
        "Our HR team conducts interviews exclusively via Telegram chat. Once hired, we will email you a mobile e-check to deposit into your personal bank and purchase home office equipment from our approved vendor portal.",
        "No prior admin experience necessary. Must be ready to start immediately and deposit startup check within 24 hours.",
        "Full medical, $65/hr starting pay for entry level.",
        "Full-time",
        "Entry level",
        "Business Supplies and Equipment",
    ),
    # Brand impersonation + suspicious domain
    (
        "Google Remote Internship Program - Guaranteed Stipend $4000/mo",
        "",
        "48000-60000",
        "Apply now for guaranteed remote internship! No coding interview needed. Fill out application and pay $25 certificate processing fee at https://google-hr-onboarding.click/verify before midnight tonight.",
        "Any student from any branch. Urgent deadline today only.",
        "Guaranteed PPO, free laptop, $4000 monthly stipend.",
        "Internship",
        "Internship",
        "Internet",
    ),
    # Reshipping / package mule scam
    (
        "Logistics Quality Inspection Agent (Home Based)",
        "",
        "65000-110000",
        "Receive high-value electronics packages at your home address, inspect labels, and forward them using prepaid labels we send via WhatsApp. Earn $4,500 monthly plus $50 per package.",
        "Valid home address and government ID photo. No logistics background required.",
        "Work from home, weekly wire transfer.",
        "Full-time",
        "Entry level",
        "Logistics and Supply Chain",
    ),
]

LOCATIONS_LEGIT = [
    "Bengaluru, KA, IN",
    "Austin, TX, US",
    "San Francisco, CA, US",
    "London, UK",
    "Hyderabad, TS, IN",
    "Toronto, ON, CA",
    "Remote - US",
    "Pune, MH, IN",
]

LOCATIONS_FRAUD = [
    "Remote / Anywhere",
    "Work From Home - All Cities",
    "",
    "US / IN / Global Remote",
    "Online Only",
]

FRAUD_MODIFIERS = [
    "Apply today before spots expire! ",
    "URGENT HIRING - NO INTERVIEW! ",
    "100% Genuine WFH Opportunity. ",
    "Contact HR Manager on WhatsApp only. ",
    "Mandatory refundable portal activation fee applies. ",
]

LEGIT_MODIFIERS = [
    "Candidates will complete an online coding assessment followed by technical interviews via official company email. ",
    "We are an equal opportunity employer. Never pay any fee during our recruitment process. ",
    "Applications are reviewed exclusively through our official careers portal. ",
    "Standard background verification is conducted post-offer at company expense. ",
]


def generate_synthetic_emscad(output_path: Path = SYNTHETIC_PATH, count: int = 240, seed: int = 42) -> Path:
    """Generate a balanced EMSCAD-schema CSV of synthetic legitimate and fraudulent job ads."""
    rng = random.Random(seed)
    rows: List[Dict[str, object]] = []
    half = count // 2

    for i in range(half):
        comp_name, comp_profile = rng.choice(LEGITIMATE_COMPANIES)
        title, dept, salary, desc, req, benefits, emp_type, exp, industry = rng.choice(LEGITIMATE_ROLES)
        mod = rng.choice(LEGIT_MODIFIERS)
        rows.append(
            {
                "job_id": i + 1,
                "title": title,
                "location": rng.choice(LOCATIONS_LEGIT),
                "department": dept,
                "salary_range": salary,
                "company_profile": comp_profile,
                "description": f"{comp_name} is hiring for {title}. {desc} {mod}",
                "requirements": req,
                "benefits": benefits,
                "telecommuting": rng.choice([0, 0, 1]),
                "has_company_logo": 1,
                "has_questions": rng.choice([0, 1]),
                "employment_type": emp_type,
                "required_experience": exp,
                "required_education": rng.choice(["Bachelor's Degree", "Master's Degree", "Associate Degree"]),
                "industry": industry,
                "function": dept,
                "fraudulent": 0,
            }
        )

    for j in range(count - half):
        title, comp_profile, salary, desc, req, benefits, emp_type, exp, industry = rng.choice(FRAUD_TEMPLATES)
        mod = rng.choice(FRAUD_MODIFIERS)
        rows.append(
            {
                "job_id": half + j + 1,
                "title": title,
                "location": rng.choice(LOCATIONS_FRAUD),
                "department": "",
                "salary_range": salary,
                "company_profile": comp_profile,
                "description": f"{mod}{desc}",
                "requirements": req,
                "benefits": benefits,
                "telecommuting": 1,
                "has_company_logo": rng.choice([0, 0, 0, 1]),
                "has_questions": 0,
                "employment_type": emp_type,
                "required_experience": exp,
                "required_education": "Unspecified",
                "industry": industry,
                "function": "",
                "fraudulent": 1,
            }
        )

    rng.shuffle(rows)
    output_path.parent.mkdir(parents=True, exist_ok=True)
    fieldnames = list(rows[0].keys())
    with output_path.open("w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=fieldnames)
        writer.writeheader()
        writer.writerows(rows)
    return output_path


def load_training_dataframe() -> Tuple[pd.DataFrame, str]:
    """
    Load EMSCAD raw dataset if available; otherwise generate/load synthetic EMSCAD dataset.
    If raw EMSCAD is present, augment with synthetic modern recruitment scams (WhatsApp/UPI/crypto)
    so both classic EMSCAD patterns and student fee scams are detected accurately.
    """
    if not SYNTHETIC_PATH.exists():
        generate_synthetic_emscad(SYNTHETIC_PATH)

    syn_df = pd.read_csv(SYNTHETIC_PATH).fillna("")
    if RAW_EMSCAD_PATH.exists():
        raw_df = pd.read_csv(RAW_EMSCAD_PATH).fillna("")
        # Subsample or keep balanced if huge, keeping all fraudulent rows + 3x legit rows
        fraud_df = raw_df[raw_df["fraudulent"] == 1]
        legit_df = raw_df[raw_df["fraudulent"] == 0].sample(
            n=min(len(raw_df[raw_df["fraudulent"] == 0]), max(len(fraud_df) * 3, 2500)),
            random_state=42,
        )
        combined = pd.concat([fraud_df, legit_df, syn_df], ignore_index=True)
        return combined, f"EMSCAD ({len(raw_df)} rows sampled to {len(fraud_df)+len(legit_df)}) + Synthetic ({len(syn_df)} rows)"

    return syn_df, f"Synthetic EMSCAD-compatible dataset ({len(syn_df)} rows)"


if __name__ == "__main__":
    path = generate_synthetic_emscad()
    print(f"Generated synthetic EMSCAD dataset at {path}")
