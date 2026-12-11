#!/usr/bin/env python3
"""Import manually verified, licensed WebP photos; no network or paid dependencies."""
import argparse
import hashlib
import json
import re
from pathlib import Path
from knowledge.photo_policy import LICENSE_PATHS, MAX_PHOTOS_PER_ARTICLE, safe_https, valid_license_url

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets"
CATALOG = ASSETS / "knowledge/catalog-v1.json"
CREDITS = ASSETS / "knowledge/photo-credits.json"
LICENSES = frozenset(LICENSE_PATHS)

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
    seen_covers = set()
    updated_ids = set()
    for row in sorted(rows, key=lambda row: row.get("additional") is True):
        ident = row["articleId"]
        additional = row.get("additional") is True
        if ident not in articles or not re.fullmatch(r"[a-z0-9-]+", ident):
            raise ValueError(f"Unknown or unsafe article ID: {ident}")
        if articles[ident].get("isArchived") or articles[ident].get("sourceStatus") == "WITHDRAWN":
            raise ValueError(f"Cannot import a new photo for a retired article: {ident}")
        if not additional:
            if ident in seen_covers:
                raise ValueError(f"Repeated cover for article: {ident}")
            seen_covers.add(ident)
        if row.get("license") not in LICENSES:
            raise ValueError(f"Unsupported license: {ident}")
        for field in ("author", "sourceUrl", "originalUrl", "licenseUrl", "description", "transformations"):
            if not isinstance(row.get(field), str) or not row[field].strip():
                raise ValueError(f"Missing {field}: {ident}")
        for field in ("sourceUrl", "originalUrl", "licenseUrl"):
            if not safe_https(row[field]):
                raise ValueError(f"Invalid URL: {ident}")
        if not valid_license_url(row["license"], row["licenseUrl"]):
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
        key = (ident, relative)
        if key in seen:
            raise ValueError(f"Repeated photo for article: {ident}")
        seen.add(key)
        current = credits.get(ident, {})
        previous_cover = articles[ident].get("imageAssetPath")
        gallery = current.get("gallery", [])
        if additional:
            if not current.get("assetPath") or current["assetPath"] != articles[ident].get("imageAssetPath"):
                raise ValueError(f"An attributed cover is required for gallery photos: {ident}")
            if relative == current["assetPath"]:
                raise ValueError(f"Gallery photo duplicates its cover: {ident}")
            photos = {item["assetPath"]: item for item in gallery}
            photos[relative] = credit
            if 1 + len(photos) > MAX_PHOTOS_PER_ARTICLE:
                raise ValueError(f"Gallery exceeds reader capacity: {ident}")
            updated = {**current, "gallery": list(photos.values())}
        else:
            remaining = [item for item in gallery if item["assetPath"] != relative]
            updated = {**credit, **({"gallery": remaining} if remaining else {})}
            articles[ident]["imageAssetPath"] = relative
        target = ASSETS / relative
        if current != updated or previous_cover != articles[ident].get("imageAssetPath") or not target.is_file() or hashlib.sha256(target.read_bytes()).hexdigest() != digest:
            pending.append((target, data))
            updated_ids.add(ident)
        credits[ident] = updated
    print(f"Проверено записей: {len(seen)}. Обновлений: {len(pending)}.")
    if not args.apply or not pending:
        return
    catalog["revision"] += 1
    for target, data in pending:
        target.parent.mkdir(parents=True, exist_ok=True)
        temporary = target.with_suffix(".tmp")
        temporary.write_bytes(data)
        temporary.replace(target)
    for ident in updated_ids:
        articles[ident]["catalogRevision"] = catalog["revision"]
    for path, obj in ((CREDITS, credits), (CATALOG, catalog)):
        temporary = path.with_suffix(".tmp")
        temporary.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        temporary.replace(path)

if __name__ == "__main__":
    main()
