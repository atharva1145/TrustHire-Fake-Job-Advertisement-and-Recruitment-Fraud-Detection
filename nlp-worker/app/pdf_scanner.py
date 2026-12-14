from __future__ import annotations

import io
import re
from typing import List, Tuple

from pypdf import PdfReader

EMAIL_REGEX = re.compile(r"[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}")
UPI_REGEX = re.compile(r"\b[a-zA-Z0-9._-]{2,}@(?:okicici|okaxis|oksbi|okhdfcbank|ybl|ibl|paytm|upi|axl)\b", re.IGNORECASE)
UPI_URI_REGEX = re.compile(r"upi://pay\?[^\s]+", re.IGNORECASE)


def extract_pdf_offer_content(pdf_bytes: bytes) -> Tuple[int, str, List[str], List[str], List[str]]:
    """
    Extract text, embedded hyperlink annotations, email addresses, and UPI payment handles
    from an uploaded offer-letter or recruitment PDF.
    """
    reader = PdfReader(io.BytesIO(pdf_bytes))
    page_texts: List[str] = []
    embedded_urls: List[str] = []

    for page in reader.pages[:15]:
        txt = page.extract_text() or ""
        if txt.strip():
            page_texts.append(txt.strip())

        annots = page.get("/Annots")
        if annots:
            for annot in annots:
                try:
                    obj = annot.get_object()
                    action = obj.get("/A")
                    if action and "/URI" in action:
                        uri = str(action["/URI"]).strip()
                        if uri and uri not in embedded_urls:
                            embedded_urls.append(uri)
                except Exception:
                    continue

    full_text = "\n".join(page_texts)
    upi_ids = list(dict.fromkeys(UPI_REGEX.findall(full_text) + UPI_URI_REGEX.findall(full_text)))
    all_emails = EMAIL_REGEX.findall(full_text)
    upi_lower = {u.lower() for u in upi_ids}
    emails = list(dict.fromkeys(e for e in all_emails if e.lower() not in upi_lower))

    return len(reader.pages), full_text, embedded_urls, emails, upi_ids
