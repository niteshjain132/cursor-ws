"""
Python sidecar for HTML/PDF text extraction.

Spring (Java 21 + Loom) calls POST /extract; the sidecar returns plain-text lines
that the Java state-machine splitter consumes.
"""

from __future__ import annotations

import io
from typing import Literal

from bs4 import BeautifulSoup
from fastapi import FastAPI, File, Form, HTTPException, UploadFile
from pydantic import BaseModel
from pypdf import PdfReader

app = FastAPI(title="CMOD Extract Sidecar", version="0.1.0")


class ExtractResponse(BaseModel):
    format: str
    lines: list[str]
    engine: str


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}


@app.post("/extract", response_model=ExtractResponse)
async def extract(
    format: Literal["HTML", "PDF"] = Form(...),
    file: UploadFile = File(...),
) -> ExtractResponse:
    raw = await file.read()
    if not raw:
        raise HTTPException(status_code=400, detail="Empty upload")

    if format == "HTML":
        lines = extract_html(raw)
        engine = "beautifulsoup4"
    elif format == "PDF":
        lines = extract_pdf(raw)
        engine = "pypdf"
    else:
        raise HTTPException(status_code=400, detail=f"Unsupported format: {format}")

    return ExtractResponse(format=format, lines=lines, engine=engine)


def extract_html(raw: bytes) -> list[str]:
    soup = BeautifulSoup(raw, "html.parser")
    pre = soup.select_one("pre, code.report, .report-body, #report")
    if pre is not None:
        text = pre.get_text("\n")
    else:
        for tag in soup(["script", "style"]):
            tag.decompose()
        text = soup.get_text("\n")
    return [line.rstrip("\r") for line in text.replace("\r\n", "\n").split("\n")]


def extract_pdf(raw: bytes) -> list[str]:
    reader = PdfReader(io.BytesIO(raw))
    chunks: list[str] = []
    for page in reader.pages:
        page_text = page.extract_text() or ""
        chunks.append(page_text)
    text = "\n".join(chunks)
    return [line.rstrip("\r") for line in text.replace("\r\n", "\n").split("\n")]
