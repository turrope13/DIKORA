#!/usr/bin/env python3
"""Import manually verified, licensed WebP photos; no network or paid dependencies."""
import argparse
import hashlib
import json
import re
from pathlib import Path
from urllib.parse import urlparse

from PIL import Image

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
        for field in ("author", "sourceUrl", "originalUrl", "licenseUrl", "description", "transformations"):
            if not isinstance(row.get(field), str) or not row[field].strip():
                raise ValueError(f"Missing {field}: {ident}")
        for field in ("sourceUrl", "originalUrl", "licenseUrl"):
            url = urlparse(row[field])
            if url.scheme != "https" or not url.hostname or url.username or url.password:
                raise ValueError(f"Invalid URL: {ident}")
        license_name, version = row["license"].lower().rsplit("-", 1)
        expected = f"/publicdomain/zero/{version}" if license_name == "cc0" else f"/licenses/{license_name.removeprefix('cc-')}/{version}"
        license_url = urlparse(row["licenseUrl"])
        if license_url.hostname != "creativecommons.org" or license_url.path.rstrip("/") != expected:
            raise ValueError(f"License URL does not match the license: {ident}")
        if row.get("identityReviewed") is not True:
            raise ValueError(f"Identity not reviewed: {ident}")
        source = (args.manifest.parent / row["file"]).resolve()
        if not source.is_relative_to(args.manifest.parent.resolve()) or source.stat().st_size > 500_000:
            raise ValueError(f"Unsafe input path or file size: {ident}")
        data = source.read_bytes()
        if not 16 <= len(data) <= 500_000 or data[:4] != b"RIFF" or data[8:12] != b"WEBP" or int.from_bytes(data[4:8], "little") + 8 != len(data):
            raise ValueError(f"Invalid or oversized WebP container: {ident}")
        with Image.open(source) as image:
            if image.format != "WEBP" or max(image.size) > 1024 or getattr(image, "is_animated", False):
                raise ValueError(f"Unexpected image format or dimensions: {ident}")
            image.load()
        digest = hashlib.sha256(data).hexdigest()
        relative = f"knowledge/photos/{digest}.webp"
        credit = {k: row[k] for k in ("author", "sourceUrl", "originalUrl", "license", "licenseUrl", "description", "transformations", "identityReviewed")}
        credit.update({"assetPath": relative, "sha256": digest})
        if articles[ident].get("imageAssetPath") != relative or credits.get(ident) != credit:
            pending.append((ident, relative, data, credit))
    print(f"Validated {len(seen)} manifest entries; {len(pending)} updates.")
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
