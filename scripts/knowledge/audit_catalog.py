#!/usr/bin/env python3
"""Offline editorial audit. Missing evidence is a review task, not proof of false content."""
import argparse
from collections import Counter
import hashlib
import json
from pathlib import Path
import re
from photo_policy import safe_https as https, valid_license_url, MAX_PHOTOS_PER_ARTICLE

ASSETS = Path(__file__).resolve().parents[2] / "app/src/main/assets"
PRIORITY = {"SAFETY": 0, "REGULATIONS": 0, "FUNGI": 1, "PLANTS": 1, "GUIDES": 2}
TAXON_CATEGORIES = {"FISH", "BIRDS", "MAMMALS", "PLANTS", "FUNGI", "INSECTS", "ARACHNIDS", "AMPHIBIANS", "REPTILES"}

def audit(catalog, credits, assets):
    articles = catalog["articles"]
    active = [a for a in articles if not a.get("isArchived") and a.get("sourceStatus") != "WITHDRAWN"]
    ids = Counter(a["id"] for a in articles)
    errors = [f"invalid or duplicate article ID: {key}" for key, n in sorted(ids.items()) if not key.strip() or n != 1]
    queue = []
    for article in active:
        reasons = []
        if not https(article.get("sourceUrl")):
            reasons.append("missing_or_invalid_https_source")
        if article["category"] in TAXON_CATEGORIES and not article.get("evidence"):
            reasons.append("missing_taxonomic_evidence")
        if article.get("sourceStatus") in ("VERIFIED", "PARTIALLY_VERIFIED") and (
                type(article.get("verifiedAt")) is not int or article["verifiedAt"] <= 0):
            reasons.append("missing_verification_date")
        if article.get("sourceStatus") != "VERIFIED":
            reasons.append("not_fully_verified")
        if reasons:
            queue.append({"id": article["id"], "category": article["category"], "reasons": reasons})
    queue.sort(key=lambda row: (PRIORITY.get(row["category"], 3), row["category"], row["id"]))
    # Coverage measures metadata only, not independent source or species verification.
    category_coverage = {}
    for article in active:
        counts = category_coverage.setdefault(article["category"], {
            "active": 0, "source_url_present": 0, "structured_evidence_present": 0,
            "verified_with_source_and_date": 0, "with_cover": 0,
        })
        counts["active"] += 1
        counts["source_url_present"] += int(https(article.get("sourceUrl")))
        counts["structured_evidence_present"] += int(bool(article.get("evidence")))
        counts["verified_with_source_and_date"] += int(
            article["sourceStatus"] == "VERIFIED" and https(article.get("sourceUrl"))
            and type(article.get("verifiedAt")) is int and article["verifiedAt"] > 0)
        counts["with_cover"] += int(bool(article.get("imageAssetPath")))
    high_risk_queue = [row for row in queue if row["category"] in {"SAFETY", "REGULATIONS", "FUNGI", "PLANTS"}]
    referenced = set()
    article_by_id = {a["id"]: a for a in articles}
    for article in articles:
        cover = article.get("imageAssetPath")
        if cover and (article["id"] not in credits or credits[article["id"]].get("assetPath") != cover):
            errors.append(f"missing or mismatched cover credit: {article['id']}")
    for ident, credit in sorted(credits.items()):
        if ident not in article_by_id or article_by_id[ident].get("imageAssetPath") != credit.get("assetPath"):
            errors.append(f"orphan credit: {ident}")
        gallery = credit.get("gallery", [])
        if not isinstance(gallery, list):
            errors.append(f"invalid gallery: {ident}")
            gallery = []
        if len(gallery) + 1 > MAX_PHOTOS_PER_ARTICLE:
            errors.append(f"gallery exceeds reader capacity: {ident}")
        seen = set()
        for photo in [credit] + gallery:
            if not isinstance(photo, dict):
                errors.append(f"invalid gallery row: {ident}")
                continue
            path, digest = photo.get("assetPath"), photo.get("sha256")
            if not isinstance(digest, str) or not re.fullmatch(r"[a-f0-9]{64}", digest) or path != f"knowledge/photos/{digest}.webp":
                errors.append(f"invalid photo path/digest: {ident}")
                continue
            if path in seen:
                errors.append(f"duplicate gallery path: {ident}")
            seen.add(path)
            referenced.add(path)
            if not all(isinstance(photo.get(k), str) and photo[k].strip() for k in ("author", "license", "description", "transformations")) or not all(https(photo.get(k)) for k in ("sourceUrl", "originalUrl", "licenseUrl")) or photo.get("identityReviewed") is not True:
                errors.append(f"incomplete photo metadata: {ident}/{path}")
            if not valid_license_url(photo.get("license"), photo.get("licenseUrl")):
                errors.append(f"license does not match allowed terms: {ident}/{path}")
            target = assets / path
            if not target.is_file() or target.is_symlink() or not 16 <= target.stat().st_size <= 500_000 or hashlib.sha256(target.read_bytes()).hexdigest() != digest:
                errors.append(f"missing or mismatched photo bytes: {path}")
    present = {p.relative_to(assets).as_posix() for p in (assets / "knowledge/photos").glob("*.webp")}
    return {
        "revision": catalog["revision"], "total": len(articles), "active": len(active),
        "status_counts": dict(sorted(Counter(a["sourceStatus"] for a in active).items())),
        "category_counts": dict(sorted(Counter(a["category"] for a in active).items())),
        "missing_https_source": sum(not https(a.get("sourceUrl")) for a in active),
        "missing_structured_evidence": sum(not a.get("evidence") for a in active),
        "taxon_records": sum(a["category"] in TAXON_CATEGORIES for a in active),
        "taxon_records_without_evidence": sum(a["category"] in TAXON_CATEGORIES and not a.get("evidence") for a in active),
        "verified_or_partial_without_date": sum("missing_verification_date" in row["reasons"] for row in queue),
        "cover_count": sum(bool(a.get("imageAssetPath")) for a in active),
        "referenced_photo_files": len(referenced),
        "unreferenced_photo_files": sorted(present - referenced),
        "category_coverage": dict(sorted(category_coverage.items())),
        "high_risk_review_count": len(high_risk_queue),
        "high_risk_review_queue": high_risk_queue,
        "review_queue": queue,
        "integrity_errors": sorted(set(errors)),
    }

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--assets", type=Path, default=ASSETS)
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()
    root = args.assets
    catalog = json.loads((root / "knowledge/catalog-v1.json").read_text(encoding="utf-8"))
    credits = json.loads((root / "knowledge/photo-credits.json").read_text(encoding="utf-8"))
    result = audit(catalog, credits, root)
    if args.report:
        args.report.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({k: v for k, v in result.items() if k not in {"review_queue", "high_risk_review_queue"}}, ensure_ascii=False, indent=2))
    return int(bool(result["integrity_errors"]))

if __name__ == "__main__":
    raise SystemExit(main())
