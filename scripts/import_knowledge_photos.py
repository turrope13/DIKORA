#!/usr/bin/env python3
"""Import manually verified, licensed WebP photos; no network or paid dependencies."""
import argparse
import hashlib
import json
import re
from pathlib import Path
from urllib.parse import urlparse

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets"
CATALOG = ASSETS / "knowledge/catalog-v1.json"
CREDITS = ASSETS / "knowledge/photo-credits.json"
LICENSES = {"CC0-1.0", "CC-BY-4.0", "CC-BY-SA-4.0", "CC-BY-3.0", "CC-BY-SA-3.0"}

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("manifest", type=Path)
    parser.add_argument("--apply", action="store_true")
    args = parser.parse_args()
    catalog = json.loads(CATALOG.read_text(encoding="utf-8"))
    articles = {a["id"]: a for a in catalog["articles"]}
    credits = json.loads(CREDITS.read_text(encoding="utf-8")) if CREDITS.exists() else {}
    rows = json.loads(args.manifest.read_text(encoding="utf-8"))
    pending = []
    seen = set()
    for row in rows:
        ident = row["articleId"]
        if ident not in articles or ident in seen or not re.fullmatch(r"[a-z0-9-]+", ident):
            raise ValueError(f"Unknown, unsafe or repeated article ID: {ident}")
        seen.add(ident)
        if row.get("license") not in LICENSES:
            raise ValueError(f"Unsupported license: {ident}")
        for field in ("author", "sourceUrl", "licenseUrl", "description"):
            if not isinstance(row.get(field), str) or not row[field].strip():
                raise ValueError(f"Missing {field}: {ident}")
        for field in ("sourceUrl", "licenseUrl"):
            url = urlparse(row[field])
            if url.scheme != "https" or not url.hostname:
                raise ValueError(f"Invalid URL: {ident}")
        if row.get("identityReviewed") is not True:
            raise ValueError(f"Identity not reviewed: {ident}")
        data = (args.manifest.parent / row["file"]).read_bytes()
        if not 16 <= len(data) <= 500_000 or data[:4] != b"RIFF" or data[8:12] != b"WEBP" or int.from_bytes(data[4:8], "little") + 8 != len(data):
            raise ValueError(f"Invalid or oversized WebP container: {ident}")
        digest = hashlib.sha256(data).hexdigest()
        relative = f"knowledge/photos/{ident}-{digest[:16]}.webp"
        credit = {k: row[k] for k in ("author", "sourceUrl", "license", "licenseUrl", "description")}
        credit.update({"assetPath": relative, "sha256": digest})
        pending.append((ident, relative, data, credit))
    print(f"Validated {len(pending)} manifest entries (container and metadata only).")
    if not args.apply or not pending:
        return
    catalog["revision"] += 1
    for ident, relative, data, credit in pending:
        target = ASSETS / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
        articles[ident]["imageAssetPath"] = relative
        articles[ident]["catalogRevision"] = catalog["revision"]
        credits[ident] = credit
    CREDITS.write_text(json.dumps(credits, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    CATALOG.write_text(json.dumps(catalog, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

if __name__ == "__main__":
    main()
