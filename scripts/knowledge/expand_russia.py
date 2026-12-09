#!/usr/bin/env python3
"""Build original Russian reference records from an editorial TSV and GBIF evidence."""
import argparse
import concurrent.futures
import csv
import hashlib
import json
import re
import sys
import time
from datetime import date
from pathlib import Path
from urllib.parse import urlencode
from urllib.request import Request, urlopen

CATALOG = Path(__file__).resolve().parents[2] / "app/src/main/assets/knowledge/catalog-v1.json"
CATEGORIES = {"FISH", "BIRDS", "MAMMALS", "PLANTS", "FUNGI", "INSECTS", "ARACHNIDS", "AMPHIBIANS", "REPTILES"}

def write_json(path, obj):
    temporary = path.with_suffix(path.suffix + ".tmp")
    temporary.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    temporary.replace(path)

def gbif(cache, endpoint, **params):
    url = "https://api.gbif.org/v1/" + endpoint + "?" + urlencode(params)
    path = cache / (hashlib.sha256(url.encode()).hexdigest() + ".json")
    if path.exists():
        return json.loads(path.read_text(encoding="utf-8"))
    error = None
    for attempt in range(3):
        try:
            request = Request(url, headers={"User-Agent": "DIKORA-Knowledge/2 (github.com/turrope13/DIKORA)"})
            with urlopen(request, timeout=15) as response:
                raw = response.read(500_001)
            if len(raw) > 500_000:
                raise ValueError("Ответ GBIF превышает лимит")
            result = {"checked": date.today().isoformat(), "data": json.loads(raw)}
            write_json(path, result)
            return result
        except OSError as exc:
            error = exc
            time.sleep(2 ** attempt)
    raise error

def resolve(row, cache):
    name = row["scientificName"]
    tax = gbif(cache, "species/match", name=name, strict="true")
    match = tax["data"]
    if match.get("matchType") != "EXACT" or match.get("rank") != "SPECIES" or match.get("canonicalName") != name:
        raise ValueError("Нет точного совпадения научного названия на уровне вида")
    key = match.get("acceptedUsageKey", match["usageKey"])
    accepted = gbif(cache, f"species/{key}")["data"] if key != match["usageKey"] else match
    canonical = accepted.get("canonicalName")
    if not canonical or accepted.get("rank") != "SPECIES":
        raise ValueError("Принятое научное название не подтверждено")
    occurrences = gbif(cache, "occurrence/search", taxon_key=key, country="RU", occurrence_status="PRESENT",
                       has_coordinate="true", has_geospatial_issue="false", limit=0)
    if not occurrences["data"]["count"]:
        raise ValueError("Нет геопривязанных записей присутствия GBIF для России")
    occurrence_url = f"https://www.gbif.org/occurrence/search?country=RU&occurrence_status=present&taxon_key={key}&has_coordinate=true&has_geospatial_issue=false"
    return dict(id=row["id"], title=row["title"], category=row["category"], summary=row["summary"], body=row["body"],
                imageAssetPath=None, regionalNotes="В GBIF найдены записи присутствия с геопривязкой для России. Они не описывают полный ареал и не подтверждают присутствие в каждом регионе.",
                seasonalNotes="", sourceTitle="GBIF — таксономия и записи присутствия в России",
                sourceUrl=occurrence_url, sourceStatus="PARTIALLY_VERIFIED", verifiedAt=None,
                isOfflineAvailable=True, isArchived=False, scientificName=canonical, regions=[],
                evidence=[
                    dict(kind="TAXONOMY", checkedOn=tax["checked"], sourceUrl=f"https://www.gbif.org/species/{key}"),
                    dict(kind="RUSSIAN_OCCURRENCES", checkedOn=occurrences["checked"], sourceUrl=occurrence_url),
                ])

def normalized(value):
    return " ".join(value.casefold().replace("ё", "е").split())

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("seed", type=Path)
    parser.add_argument("--cache", type=Path, required=True)
    parser.add_argument("--report", type=Path, required=True)
    parser.add_argument("--regions", type=Path)
    parser.add_argument("--apply", action="store_true")
    args = parser.parse_args()
    args.cache.mkdir(parents=True, exist_ok=True)
    catalog = json.loads(CATALOG.read_text(encoding="utf-8"))
    with args.seed.open(encoding="utf-8", newline="") as source:
        rows = list(csv.DictReader(source, delimiter="\t"))
    regional_review = {}
    if args.regions:
        with args.regions.open(encoding="utf-8", newline="") as source:
            for row in csv.DictReader(source, delimiter="\t"):
                regions = row["regions"].split()
                subjects = row["subjects"].split("|")
                if not regions or len(set(regions)) != len(regions) or len(set(subjects)) != len(subjects) or not all(subjects):
                    raise ValueError(f"Неверная региональная разметка: {row['articleId']}")
                regional_review[row["articleId"]] = (regions, subjects)
    all_ids = {a["id"] for a in catalog["articles"]}
    titles = {normalized(a["title"]) for a in catalog["articles"]}
    names = {normalized(a["scientificName"]) for a in catalog["articles"] if a.get("scientificName")}
    known_keys = {e["sourceUrl"] for a in catalog["articles"] for e in a.get("evidence", []) if e["kind"] == "TAXONOMY"}
    pending, failures, skipped = [], [], []
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
        futures = []
        for row in rows:
            ident = row["id"]
            if ident in all_ids or normalized(row["title"]) in titles:
                skipped.append(ident)
                continue
            if (not re.fullmatch(r"[a-z0-9-]+", ident) or row["category"] not in CATEGORIES or
                not all(row.get(field, "").strip() for field in ("title", "scientificName", "summary", "body"))):
                failures.append({"id": ident, "reason": "Неверные редакционные поля"})
                continue
            all_ids.add(ident)
            futures.append((ident, pool.submit(resolve, row, args.cache)))
        for ident, future in futures:
            try:
                article = future.result()
                name = normalized(article["scientificName"])
                title = normalized(article["title"])
                key = article["evidence"][0]["sourceUrl"]
                if name in names or title in titles or key in known_keys:
                    skipped.append(ident)
                    continue
                names.add(name)
                titles.add(title)
                known_keys.add(key)
                if ident in regional_review:
                    article["regions"], article["subjects"] = regional_review[ident]
                    article["regionalNotes"] = ("В выборке GBIF для России встречаются записи из указанных субъектов. "
                                                "Список не описывает полный ареал, тип популяции или охранный статус.")
                pending.append(article)
            except Exception as exc:
                failures.append({"id": ident, "reason": str(exc)})
    if pending and args.apply:
        catalog["revision"] += 1
        for article in pending:
            article["catalogRevision"] = catalog["revision"]
        catalog["articles"].extend(pending)
        write_json(CATALOG, catalog)
    write_json(args.report, {"candidates": len(rows), "added": [a["id"] for a in pending] if args.apply else [],
                             "eligible": [a["id"] for a in pending], "skipped": skipped, "errors": failures})
    print(f"Готовы: {len(pending)}. Пропущены: {len(skipped)}. Ошибки: {len(failures)}.")

if __name__ == "__main__":
    sys.exit(main())
