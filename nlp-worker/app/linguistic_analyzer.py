from __future__ import annotations

import re
from typing import List, Optional, Tuple

from app.schemas import LinguisticSignal, SalaryAnalysisResult

FEE_PATTERNS = [
    r"\bregistration\s+fee\b",
    r"\brefundable\s+(?:security\s+)?deposit\b",
    r"\bsecurity\s+deposit\b",
    r"\btraining\s+(?:kit\s+)?fee\b",
    r"\bportal\s+activation\s+fee\b",
    r"\bprocessing\s+fee\b",
    r"\bcertificate\s+(?:processing\s+)?fee\b",
    r"\bverification\s+fee\b",
    r"\bpay\s+(?:rs\.?|inr|\$|usd)?\s*\d+",
    r"\bupfront\s+(?:fee|payment|deposit)\b",
    r"\binitial\s+(?:refundable\s+)?deposit\b",
    r"\bgift\s+card\b",
    r"\busdt\s+(?:deposit|wallet)\b",
]

OFF_PLATFORM_PATTERNS = [
    r"\bwhatsapp\b",
    r"\btelegram\b",
    r"wa\.me/",
    r"t\.me/",
    r"\bexclusively\s+via\s+(?:telegram|whatsapp)\b",
    r"\bdm\s+on\s+(?:whatsapp|telegram|instagram)\b",
]

URGENCY_PATTERNS = [
    r"\bno\s+(?:coding\s+)?interview(?:\s+(?:required|needed))?\b",
    r"\bdirect\s+(?:selection|offer)\b",
    r"\binstant\s+joining\b",
    r"\bimmediate\s+(?:hiring|start)\b",
    r"\bwithin\s+24\s+hours\b",
    r"\bbefore\s+midnight\b",
    r"\blimited\s+\d*\s*(?:seats|spots|slots)\b",
    r"\bfast\s+action\s+required\b",
    r"\burgent\s+hiring\b",
]

HARVESTING_PATTERNS = [
    r"\baadhaar\b",
    r"\bpan\s*(?:card|number)?\b",
    r"\bssn\b",
    r"\bsocial\s+security\s+number\b",
    r"\bbank\s+account\s+number\b",
    r"\batm\s+pin\b",
    r"\bdeposit\s+(?:startup\s+|mobile\s+e-?)?check\b",
    r"\bforward\s+client\s+funds\b",
    r"\bforward\s+(?:them|packages)\b",
]

UNREALISTIC_PROMISE_PATTERNS = [
    r"\bno\s+experience\s+(?:needed|required|necessary)\b",
    r"\b100%\s+genuine\b",
    r"\bguaranteed\s+(?:rs\.?|inr|\$|usd|ppo|stipend|income|payout)\b",
    r"\bdaily\s+(?:bank\s+transfer|payout)\b",
    r"\bwork\s+[12]\s+hours?\s+daily\b",
    r"\bearn\s+\$?\d+\s*(?:to|-)\s*\$?\d+\s*per\s*day\b",
    r"\bguaranteed\s+remote\s+internship\b",
]

CURRENCY_TO_USD = {
    "USD": 1.0,
    "INR": 0.012,
    "EUR": 1.08,
    "GBP": 1.27,
    "CAD": 0.73,
}

PERIOD_TO_ANNUAL = {
    "HOUR": 2080.0,
    "DAY": 260.0,
    "WEEK": 52.0,
    "MONTH": 12.0,
    "YEAR": 1.0,
}


def _find_matches(text: str, patterns: List[str]) -> List[str]:
    matches: List[str] = []
    for pat in patterns:
        for m in re.finditer(pat, text, flags=re.IGNORECASE):
            val = m.group(0).strip()
            if val and val.lower() not in {x.lower() for x in matches}:
                matches.append(val)
    return matches


def analyze_salary_claims(
    title: str,
    full_text: str,
    salary_min: Optional[float],
    salary_max: Optional[float],
    currency: str,
    period: str,
    experience_level: str,
) -> SalaryAnalysisResult:
    """Detect misleading or absurd salary claims relative to role seniority."""
    curr = (currency or "USD").upper()
    per = (period or "YEAR").upper()
    rate = CURRENCY_TO_USD.get(curr, 1.0)
    mult = PERIOD_TO_ANNUAL.get(per, 1.0)

    ann_min = round(salary_min * rate * mult, 2) if salary_min is not None else None
    ann_max = round(salary_max * rate * mult, 2) if salary_max is not None else None

    score = 0
    reasons: List[str] = []

    text_lower = f"{title} {full_text}".lower()
    is_entry_or_intern = any(
        k in f"{title} {experience_level}".lower()
        for k in ("intern", "entry", "trainee", "fresher", "data entry", "rating", "no experience")
    )

    # Check inline salary claims like "$85/hr" or "Rs 45,000 weekly"
    if re.search(r"\$\s*(?:[6-9]\d|[1-9]\d{2,})\s*/?\s*hr", text_lower) and is_entry_or_intern:
        score += 55
        reasons.append("Entry-level or data-entry role claims unusually high hourly pay ($60+/hr).")
    if re.search(r"(?:rs\.?|inr)\s*[3-9]\d,?\d{3}\s*(?:weekly|per\s*week|daily)", text_lower):
        score += 65
        reasons.append("Claims guaranteed high weekly/daily INR payouts typical of task/data-entry scams.")
    if re.search(r"\$\s*(?:[2-9]\d{2}|[1-9]\d{3})\s*(?:to|-)\s*\$?\d+\s*per\s*day", text_lower):
        score += 65
        reasons.append("Promises extreme daily USD payouts ($200+/day) for minimal tasks.")

    if ann_max is not None:
        if is_entry_or_intern and ann_max > 110_000:
            score += 45
            reasons.append(f"Annualized max compensation (~${ann_max:,.0f} USD) is abnormal for an entry-level/intern listing.")
        if ann_min is not None and ann_max > 0 and ann_min > ann_max:
            score += 20
            reasons.append("Salary minimum exceeds maximum.")
        if ann_max > 350_000:
            score += 35
            reasons.append(f"Extreme annualized compensation claim (~${ann_max:,.0f} USD).")

    score = min(100, score)
    return SalaryAnalysisResult(
        suspicious=score >= 35,
        score=score,
        annualized_min_usd=ann_min,
        annualized_max_usd=ann_max,
        reason=" ".join(reasons) if reasons else "Compensation range appears consistent with role level.",
    )


def analyze_linguistic_signals(
    title: str,
    company_profile: str,
    description: str,
    requirements: str,
    benefits: str,
    salary_min: Optional[float],
    salary_max: Optional[float],
    salary_currency: str,
    salary_period: str,
    experience_level: str,
) -> Tuple[int, List[LinguisticSignal], List[str], SalaryAnalysisResult]:
    """Run rule-based linguistic fraud detection and return (score, signals, highlights, salary)."""
    full_text = "\n".join(filter(None, [title, company_profile, description, requirements, benefits]))
    signals: List[LinguisticSignal] = []
    highlights: List[str] = []

    fee_hits = _find_matches(full_text, FEE_PATTERNS)
    if fee_hits:
        highlights.extend(fee_hits)
        signals.append(
            LinguisticSignal(
                code="REGISTRATION_FEE_REQUEST",
                category="LINGUISTIC",
                severity="CRITICAL",
                weight=45,
                title="Upfront registration, deposit, or kit fee requested",
                evidence=f"Detected payment/fee solicitation language: {', '.join(fee_hits[:5])}",
                matched_terms=fee_hits,
            )
        )

    harvest_hits = _find_matches(full_text, HARVESTING_PATTERNS)
    if harvest_hits:
        highlights.extend(harvest_hits)
        signals.append(
            LinguisticSignal(
                code="SENSITIVE_DATA_OR_MONEY_MULE",
                category="LINGUISTIC",
                severity="CRITICAL",
                weight=40,
                title="Requests sensitive financial/ID credentials or fund forwarding",
                evidence=f"Detected high-risk credential/check-cashing phrases: {', '.join(harvest_hits[:5])}",
                matched_terms=harvest_hits,
            )
        )

    off_platform_hits = _find_matches(full_text, OFF_PLATFORM_PATTERNS)
    if off_platform_hits:
        highlights.extend(off_platform_hits)
        signals.append(
            LinguisticSignal(
                code="OFF_PLATFORM_INTERVIEW",
                category="LINGUISTIC",
                severity="HIGH",
                weight=25,
                title="Recruitment directed to WhatsApp/Telegram instead of corporate channels",
                evidence=f"Off-platform messaging channels referenced: {', '.join(off_platform_hits[:5])}",
                matched_terms=off_platform_hits,
            )
        )

    urgency_hits = _find_matches(full_text, URGENCY_PATTERNS)
    if urgency_hits:
        highlights.extend(urgency_hits)
        signals.append(
            LinguisticSignal(
                code="URGENCY_AND_BYPASS_INTERVIEW",
                category="LINGUISTIC",
                severity="HIGH",
                weight=20,
                title="High-pressure urgency or no-interview direct hiring claim",
                evidence=f"Urgency/bypass indicators found: {', '.join(urgency_hits[:5])}",
                matched_terms=urgency_hits,
            )
        )

    promise_hits = _find_matches(full_text, UNREALISTIC_PROMISE_PATTERNS)
    if promise_hits:
        highlights.extend(promise_hits)
        signals.append(
            LinguisticSignal(
                code="UNREALISTIC_GUARANTEES",
                category="LINGUISTIC",
                severity="MEDIUM",
                weight=15,
                title="Unrealistic guaranteed payout or zero-qualification claims",
                evidence=f"Promotional scam phrasing: {', '.join(promise_hits[:5])}",
                matched_terms=promise_hits,
            )
        )

    if not company_profile or len(company_profile.strip()) < 20:
        signals.append(
            LinguisticSignal(
                code="MISSING_COMPANY_PROFILE",
                category="COMPANY",
                severity="MEDIUM",
                weight=12,
                title="Missing or minimal company background description",
                evidence="Job advertisement provides no verifiable company profile (strong EMSCAD fraud correlate).",
                matched_terms=[],
            )
        )

    # Check excessive uppercase / exclamation marks
    letters = [c for c in full_text if c.isalpha()]
    upper_ratio = sum(1 for c in letters if c.isupper()) / max(len(letters), 1)
    exclamations = full_text.count("!")
    if upper_ratio > 0.28 or exclamations >= 4:
        signals.append(
            LinguisticSignal(
                code="SENSATIONAL_FORMATTING",
                category="LINGUISTIC",
                severity="LOW",
                weight=8,
                title="Excessive capitalization or exclamation punctuation",
                evidence=f"Uppercase ratio {upper_ratio:.0%}, exclamation marks: {exclamations}.",
                matched_terms=[],
            )
        )

    salary_res = analyze_salary_claims(
        title=title,
        full_text=full_text,
        salary_min=salary_min,
        salary_max=salary_max,
        currency=salary_currency,
        period=salary_period,
        experience_level=experience_level,
    )
    if salary_res.suspicious:
        signals.append(
            LinguisticSignal(
                code="MISLEADING_SALARY_CLAIM",
                category="LINGUISTIC",
                severity="HIGH",
                weight=22,
                title="Misleading or unrealistic salary claim",
                evidence=salary_res.reason,
                matched_terms=[],
            )
        )

    # Bounded linguistic score 0..100
    raw_weight = sum(s.weight for s in signals)
    linguistic_score = min(100, raw_weight)

    # Deduplicate highlights preserving order
    seen = set()
    dedup_highlights = []
    for h in highlights:
        hl = h.lower()
        if hl not in seen:
            seen.add(hl)
            dedup_highlights.append(h)

    return linguistic_score, signals, dedup_highlights, salary_res
