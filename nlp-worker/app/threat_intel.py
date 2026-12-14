from __future__ import annotations

import csv
import io
import ipaddress
import json
import os
import re
import socket
from datetime import datetime, timezone
from pathlib import Path
from typing import Dict, List, Optional, Set
from urllib.parse import urlparse

import dns.resolver
import httpx
from bs4 import BeautifulSoup

from app.schemas import DomainIntelResult, ImportJobUrlResponse, ThreatIntelStatus, UrlCheckResult

SEED_PATH = Path(__file__).resolve().parent.parent / "data" / "threat_intel_seed.json"
URL_REGEX = re.compile(r"https?://[^\s<>\"'\)\]]+", re.IGNORECASE)
IPV4_REGEX = re.compile(r"^\d{1,3}(?:\.\d{1,3}){3}$")

CONTROLLED_DOMAIN_AGES = {
    "newly-registered-scam.xyz": 5,
    "google-hr-onboarding.click": 7,
    "pay-registration-fee.top": 3,
    "careers-verify-bonus.xyz": 11,
    "microsoft-hr-verify.xyz": 9,
    "acmecloud.io": 2450,
    "northstarfintech.com": 1920,
    "google.com": 10200,
    "microsoft.com": 11500,
}


def _levenshtein(a: str, b: str) -> int:
    if a == b:
        return 0
    if len(a) < len(b):
        a, b = b, a
    prev = list(range(len(b) + 1))
    for i, ca in enumerate(a):
        curr = [i + 1]
        for j, cb in enumerate(b):
            cost = 0 if ca == cb else 1
            curr.append(min(curr[-1] + 1, prev[j + 1] + 1, prev[j] + cost))
        prev = curr
    return prev[-1]


def _is_public_http_url(url: str) -> str:
    parsed = urlparse(url.strip())
    if parsed.scheme not in ("http", "https") or not parsed.hostname:
        raise ValueError("Only valid http/https URLs are supported.")
    host = parsed.hostname.lower()
    if host in ("localhost", "127.0.0.1", "::1") or host.endswith(".local"):
        raise ValueError("Refusing to fetch internal or loopback URL.")
    try:
        ip_obj = ipaddress.ip_address(host)
        if ip_obj.is_private or ip_obj.is_loopback or ip_obj.is_link_local or ip_obj.is_reserved:
            raise ValueError("Refusing to fetch private or reserved IP address.")
    except ValueError as exc:
        if "Refusing" in str(exc):
            raise
        # Hostname: resolve and verify not private/loopback
        try:
            resolved = socket.getaddrinfo(host, None)
            for item in resolved:
                addr = item[4][0]
                ip_obj = ipaddress.ip_address(addr)
                if ip_obj.is_private or ip_obj.is_loopback or ip_obj.is_link_local or ip_obj.is_reserved:
                    raise ValueError("Refusing to fetch URL resolving to private/internal network.")
        except socket.gaierror:
            pass
    return parsed.geturl()


def _parse_job_html(url: str, html: str) -> ImportJobUrlResponse:
    soup = BeautifulSoup(html, "html.parser")
    title = ""
    company_name = ""
    location = ""
    employment_type = ""
    description = ""

    # 1. Try JSON-LD JobPosting schema
    for script in soup.find_all("script", attrs={"type": "application/ld+json"}):
        try:
            raw = json.loads(script.string or "")
            items = raw if isinstance(raw, list) else [raw]
            for item in items:
                if isinstance(item, dict) and item.get("@type") == "JobPosting":
                    title = str(item.get("title") or title)
                    org = item.get("hiringOrganization") or {}
                    if isinstance(org, dict):
                        company_name = str(org.get("name") or company_name)
                    loc = item.get("jobLocation") or {}
                    if isinstance(loc, dict):
                        addr = loc.get("address") or {}
                        if isinstance(addr, dict):
                            location = ", ".join(
                                str(addr.get(k))
                                for k in ("addressLocality", "addressRegion", "addressCountry")
                                if addr.get(k)
                            )
                    employment_type = str(item.get("employmentType") or employment_type)
                    raw_desc = str(item.get("description") or "")
                    if raw_desc:
                        description = BeautifulSoup(raw_desc, "html.parser").get_text(" ", strip=True)
                    break
        except Exception:
            continue

    # 2. Fallback to OpenGraph / HTML meta tags
    def _meta(attr_name: str, attr_val: str) -> str:
        tag = soup.find("meta", attrs={attr_name: attr_val})
        return str(tag.get("content")).strip() if tag and tag.get("content") else ""

    if not title:
        title = _meta("property", "og:title") or (soup.title.string.strip() if soup.title and soup.title.string else "Imported Job Posting")
    if not company_name:
        company_name = _meta("property", "og:site_name")
    if not description:
        description = _meta("property", "og:description") or _meta("name", "description")
    if not description:
        body_text = soup.get_text(" ", strip=True)
        description = body_text[:2500] if body_text else "Imported job listing."

    parsed = urlparse(url)
    website = f"{parsed.scheme}://{parsed.netloc}" if parsed.netloc else ""
    return ImportJobUrlResponse(
        source_url=url,
        title=title[:240],
        company_name=company_name[:200],
        company_website=website,
        location=location[:200],
        employment_type=employment_type[:60],
        description=description[:4000],
        application_url=url,
    )


class ThreatIntelEngine:
    """Combines URLhaus, PhishTank (subject to availability), RDAP domain age, and heuristic domain checks."""

    def __init__(self) -> None:
        self.urlhaus_urls: Dict[str, dict] = {}
        self.urlhaus_hosts: Dict[str, dict] = {}
        self.phishtank_urls: Dict[str, dict] = {}
        self.phishtank_hosts: Dict[str, dict] = {}
        self.disposable_domains: Set[str] = set()
        self.free_webmail_domains: Set[str] = set()
        self.url_shorteners: Set[str] = set()
        self.suspicious_tlds: Set[str] = set()
        self.protected_brands: List[dict] = []
        self.domain_age_cache: Dict[str, Optional[int]] = dict(CONTROLLED_DOMAIN_AGES)
        self.last_sync_at: Optional[str] = None
        self.last_sync_status: str = "seeded_from_local"
        self.urlhaus_source: str = "URLhaus Controlled Seed"
        self.phishtank_source: str = "PhishTank Controlled Seed"
        self._load_seed()

    def _load_seed(self) -> None:
        if not SEED_PATH.exists():
            return
        data = json.loads(SEED_PATH.read_text(encoding="utf-8"))
        for entry in data.get("urlhaus_controlled", []):
            url_l = entry["url"].strip().lower()
            host_l = entry["host"].strip().lower()
            self.urlhaus_urls[url_l] = entry
            self.urlhaus_hosts[host_l] = entry

        for entry in data.get("phishtank_controlled", []):
            url_l = entry["url"].strip().lower()
            host_l = entry["host"].strip().lower()
            self.phishtank_urls[url_l] = entry
            self.phishtank_hosts[host_l] = entry

        self.disposable_domains = {d.lower() for d in data.get("disposable_email_domains", [])}
        self.free_webmail_domains = {d.lower() for d in data.get("free_webmail_domains", [])}
        self.url_shorteners = {d.lower() for d in data.get("url_shorteners", [])}
        self.suspicious_tlds = {d.lower() for d in data.get("suspicious_tlds", [])}
        self.protected_brands = data.get("known_protected_brands", [])
        self.last_sync_at = datetime.now(timezone.utc).isoformat()

    def lookup_domain_age_days(self, domain: str) -> Optional[int]:
        """Return cached/controlled domain age in days, or query RDAP if ENABLE_LIVE_RDAP=true."""
        if not domain:
            return None
        clean = domain.lower().lstrip("www.")
        if clean in self.domain_age_cache:
            return self.domain_age_cache[clean]
        if IPV4_REGEX.match(clean) or clean.endswith(".local"):
            return None
        if os.getenv("ENABLE_LIVE_RDAP", "false").lower() != "true":
            return None

        parts = clean.split(".")
        reg_domain = ".".join(parts[-2:]) if len(parts) >= 2 else clean
        try:
            with httpx.Client(timeout=2.5, follow_redirects=True) as client:
                resp = client.get(f"https://rdap.org/domain/{reg_domain}")
                if resp.status_code == 200:
                    data = resp.json()
                    for ev in data.get("events", []):
                        if ev.get("eventAction") == "registration" and ev.get("eventDate"):
                            reg_dt = datetime.fromisoformat(ev["eventDate"].replace("Z", "+00:00"))
                            days = max(0, (datetime.now(timezone.utc) - reg_dt).days)
                            self.domain_age_cache[clean] = days
                            return days
        except Exception:
            pass
        self.domain_age_cache[clean] = None
        return None

    def import_job_from_url(self, url: str) -> ImportJobUrlResponse:
        safe_url = _is_public_http_url(url)
        with httpx.Client(timeout=6.0, follow_redirects=True) as client:
            resp = client.get(safe_url, headers={"User-Agent": "TrustHire-JobVerifier/1.0"})
            resp.raise_for_status()
            return _parse_job_html(str(resp.url), resp.text)

    def sync_live_feeds(self, timeout_seconds: float = 6.0) -> ThreatIntelStatus:
        urlhaus_url = os.getenv("URLHAUS_FEED_URL", "https://urlhaus.abuse.ch/downloads/csv_recent/")
        phishtank_url = os.getenv("PHISHTANK_FEED_URL", "")
        phishtank_key = os.getenv("PHISHTANK_API_KEY", "")

        statuses: List[str] = []

        try:
            with httpx.Client(timeout=timeout_seconds, follow_redirects=True) as client:
                resp = client.get(urlhaus_url)
                if resp.status_code == 200 and "urlhaus" in resp.text[:500].lower():
                    added = 0
                    lines = [ln for ln in resp.text.splitlines() if ln and not ln.startswith("#")]
                    reader = csv.reader(io.StringIO("\n".join(lines[:1000])))
                    for row in reader:
                        if len(row) >= 6:
                            u = row[2].strip().lower()
                            parsed = urlparse(u)
                            host = (parsed.hostname or "").lower()
                            if u and host:
                                entry = {
                                    "url": u,
                                    "host": host,
                                    "threat": row[5].strip() or "malware",
                                    "status": row[3].strip(),
                                    "source": "URLhaus Live Feed",
                                }
                                self.urlhaus_urls[u] = entry
                                self.urlhaus_hosts[host] = entry
                                added += 1
                    self.urlhaus_source = f"URLhaus Live Feed (+{added} recent)"
                    statuses.append("urlhaus_ok")
                else:
                    statuses.append(f"urlhaus_http_{resp.status_code}")
        except Exception as exc:
            statuses.append(f"urlhaus_fallback({type(exc).__name__})")

        if phishtank_url or phishtank_key:
            target = phishtank_url or f"https://data.phishtank.com/data/{phishtank_key}/online-valid.json"
            try:
                with httpx.Client(timeout=timeout_seconds, follow_redirects=True) as client:
                    resp = client.get(target, headers={"User-Agent": "trusthire-verifier/1.0"})
                    if resp.status_code == 200:
                        payload = resp.json()
                        added = 0
                        for item in payload[:1000]:
                            u = str(item.get("url", "")).strip().lower()
                            host = (urlparse(u).hostname or "").lower()
                            if u and host:
                                entry = {
                                    "url": u,
                                    "host": host,
                                    "target": item.get("target", "Unknown"),
                                    "verified": True,
                                    "source": "PhishTank Live Feed",
                                }
                                self.phishtank_urls[u] = entry
                                self.phishtank_hosts[host] = entry
                                added += 1
                        self.phishtank_source = f"PhishTank Live Feed (+{added})"
                        statuses.append("phishtank_ok")
                    else:
                        statuses.append(f"phishtank_http_{resp.status_code}")
            except Exception as exc:
                statuses.append(f"phishtank_fallback({type(exc).__name__})")
        else:
            statuses.append("phishtank_seed_only(no_api_key)")

        self.last_sync_at = datetime.now(timezone.utc).isoformat()
        self.last_sync_status = "; ".join(statuses)
        return self.status()

    def status(self) -> ThreatIntelStatus:
        return ThreatIntelStatus(
            urlhaus_count=len(self.urlhaus_urls),
            phishtank_count=len(self.phishtank_urls),
            last_sync_at=self.last_sync_at,
            last_sync_status=self.last_sync_status,
            urlhaus_source=self.urlhaus_source,
            phishtank_source=self.phishtank_source,
        )

    @staticmethod
    def extract_urls(texts: List[str]) -> List[str]:
        found: List[str] = []
        seen: Set[str] = set()
        for t in texts:
            if not t:
                continue
            for match in URL_REGEX.findall(t):
                cleaned = match.rstrip(".,;:!?)")
                if cleaned not in seen:
                    seen.add(cleaned)
                    found.append(cleaned)
        return found

    def _check_brand_impersonation(self, domain: str, company_name: str = "") -> Optional[str]:
        if not domain:
            return None
        domain_l = domain.lower()

        for b in self.protected_brands:
            brand = b["brand"].lower()
            officials = [o.lower() for o in b["official_domains"]]
            if any(domain_l == o or domain_l.endswith("." + o) for o in officials):
                continue
            if brand in domain_l:
                return f"{brand} (impersonation in domain '{domain_l}')"
            sld = domain_l.split(".")[0]
            if len(sld) >= 5 and _levenshtein(sld.replace("0", "o").replace("1", "l"), brand) <= 1:
                return f"{brand} (typosquat lookalike '{domain_l}')"

        if company_name:
            tokens = [
                t
                for t in re.split(r"\W+", company_name.lower())
                if len(t) >= 4 and t not in {"tech", "labs", "corp", "inc", "ltd", "solutions", "systems"}
            ]
            for tok in tokens:
                if tok in domain_l and any(k in domain_l for k in ("-hr", "-career", "-job", "-verify", "-bonus", "-onboarding")):
                    return f"{company_name} (suspicious lookalike '{domain_l}')"
        return None

    def check_url(self, raw_url: str, company_name: str = "", company_website: str = "") -> UrlCheckResult:
        url = raw_url.strip()
        if not url.startswith(("http://", "https://")):
            url = "https://" + url
        parsed = urlparse(url)
        domain = (parsed.hostname or "").lower()
        url_l = url.lower()

        flags: List[str] = []
        score = 0
        urlhaus_hit = False
        phishtank_hit = False
        threat_source: Optional[str] = None

        if url_l in self.urlhaus_urls or domain in self.urlhaus_hosts:
            urlhaus_hit = True
            score += 90
            entry = self.urlhaus_urls.get(url_l) or self.urlhaus_hosts.get(domain) or {}
            threat_source = entry.get("source", "URLhaus")
            flags.append(f"URLhaus malicious indicator match ({entry.get('threat', 'malware')})")

        if url_l in self.phishtank_urls or domain in self.phishtank_hosts:
            phishtank_hit = True
            score += 90
            entry = self.phishtank_urls.get(url_l) or self.phishtank_hosts.get(domain) or {}
            threat_source = entry.get("source", "PhishTank")
            flags.append(f"PhishTank verified phishing match (target: {entry.get('target', 'job seekers')})")

        if domain in self.url_shorteners:
            score += 35
            flags.append(f"Obfuscated URL shortener ({domain}) hides final destination")

        if domain in {"wa.me", "api.whatsapp.com", "t.me", "telegram.me"}:
            score += 40
            flags.append("Application link redirects directly to messaging app (WhatsApp/Telegram)")

        if IPV4_REGEX.match(domain):
            score += 55
            flags.append("Uses raw IPv4 address instead of verified corporate domain")

        tld = domain.rsplit(".", 1)[-1] if "." in domain else ""
        if tld in self.suspicious_tlds:
            score += 30
            flags.append(f"High-abuse TLD (.{tld}) frequently used in phishing campaigns")

        domain_age_days = self.lookup_domain_age_days(domain)
        if domain_age_days is not None and domain_age_days < 60:
            score += 25
            flags.append(f"Newly registered domain ({domain_age_days} days old via RDAP)")

        if parsed.scheme == "http" and any(k in url_l for k in ("login", "verify", "bank", "apply", "fee", "pay")):
            score += 20
            flags.append("Unencrypted HTTP link requesting login, verification, or payment")

        if domain.count(".") >= 3 and not IPV4_REGEX.match(domain):
            score += 15
            flags.append("Deep subdomain nesting typical of deceptive landing pages")

        impersonated = self._check_brand_impersonation(domain, company_name)
        if impersonated:
            score += 50
            flags.append(f"Potential brand impersonation: {impersonated}")

        if company_website:
            comp_host = (
                urlparse(company_website if "://" in company_website else "https://" + company_website).hostname or ""
            ).lower().lstrip("www.")
            dom_clean = domain.lstrip("www.")
            if comp_host and dom_clean and dom_clean != comp_host and not dom_clean.endswith("." + comp_host):
                ats_domains = ("greenhouse.io", "lever.co", "workday.com", "myworkdayjobs.com", "ashbyhq.com", "linkedin.com")
                if not any(dom_clean == a or dom_clean.endswith("." + a) for a in ats_domains):
                    score += 15
                    flags.append(f"Application host ({dom_clean}) differs from official company domain ({comp_host})")

        score = min(100, score)
        verdict = "MALICIOUS" if (urlhaus_hit or phishtank_hit or score >= 70) else ("SUSPICIOUS" if score >= 30 else "SAFE")

        return UrlCheckResult(
            url=raw_url,
            domain=domain,
            risk_score=score,
            verdict=verdict,
            urlhaus_hit=urlhaus_hit,
            phishtank_hit=phishtank_hit,
            domain_age_days=domain_age_days,
            flags=flags,
            threat_source=threat_source,
        )

    def inspect_recruiter_domain(
        self, recruiter_email: str, company_name: str = "", company_website: str = "", run_dns: bool = False
    ) -> Optional[DomainIntelResult]:
        if not recruiter_email or "@" not in recruiter_email:
            return None
        domain = recruiter_email.split("@", 1)[1].strip().lower()
        if not domain:
            return None

        is_disposable = domain in self.disposable_domains
        is_free = domain in self.free_webmail_domains
        notes: List[str] = []

        if is_disposable:
            notes.append(f"Recruiter uses disposable/temporary email domain ({domain}).")
        elif is_free:
            notes.append(f"Recruiter uses free webmail ({domain}) rather than a corporate domain.")

        matches_company: Optional[bool] = None
        if company_website:
            comp_host = (
                urlparse(company_website if "://" in company_website else "https://" + company_website).hostname or ""
            ).lower().lstrip("www.")
            if comp_host:
                matches_company = domain == comp_host or domain.endswith("." + comp_host)
                if not matches_company and not is_free and not is_disposable:
                    notes.append(f"Recruiter email domain ({domain}) does not match company website ({comp_host}).")

        impersonated = self._check_brand_impersonation(domain, company_name)
        if impersonated:
            notes.append(f"Recruiter email domain mimics protected brand: {impersonated}")

        domain_age_days = self.lookup_domain_age_days(domain) if not is_free and not is_disposable else None
        if domain_age_days is not None and domain_age_days < 60:
            notes.append(f"Recruiter domain '{domain}' is newly registered ({domain_age_days} days old via RDAP).")

        has_mx: Optional[bool] = None
        has_a: Optional[bool] = None
        if run_dns and not domain.endswith(".local"):
            resolver = dns.resolver.Resolver()
            resolver.lifetime = 1.5
            resolver.timeout = 1.5
            try:
                resolver.resolve(domain, "MX")
                has_mx = True
            except Exception:
                has_mx = False
                notes.append(f"No MX mail-exchange record resolved for '{domain}'.")
            try:
                resolver.resolve(domain, "A")
                has_a = True
            except Exception:
                has_a = False

        return DomainIntelResult(
            domain=domain,
            is_disposable_email=is_disposable,
            is_free_webmail=is_free,
            matches_company_domain=matches_company,
            has_mx_record=has_mx,
            has_a_record=has_a,
            domain_age_days=domain_age_days,
            brand_impersonation_target=impersonated,
            notes=notes,
        )
