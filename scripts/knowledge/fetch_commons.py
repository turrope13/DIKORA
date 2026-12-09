#!/usr/bin/env python3
"""Stage a bounded batch of Commons photos selected by an editor."""
import argparse
import csv
import hashlib
import html
import json
import re
import time
from pathlib import Path
from urllib.parse import urlencode, urlsplit
from urllib.request import Request, urlopen

from PIL import Image, ImageOps

LICENSES = {"CC0": "CC0-1.0", "CC BY 4.0": "CC-BY-4.0", "CC BY-SA 4.0": "CC-BY-SA-4.0",
            "CC BY 3.0": "CC-BY-3.0", "CC BY-SA 3.0": "CC-BY-SA-3.0"}
USER_AGENT = "DIKORA-Knowledge/2 (github.com/turrope13/DIKORA)"

def fetch(url, host, cap, cache):
    path = cache / (hashlib.sha256(url.encode()).hexdigest() + ".download")
    parsed = urlsplit(url)
    if parsed.scheme != "https" or parsed.netloc != host:
        raise ValueError("Ожидался адрес Wikimedia по HTTPS")
    if path.exists():
        if path.stat().st_size > cap:
            raise ValueError("Размер сохранённого источника превышает предел")
        return path
    for attempt in range(3):
        try:
            with urlopen(Request(url, headers={"User-Agent": USER_AGENT}), timeout=20) as response:
                target = urlsplit(response.geturl())
                if target.scheme != "https" or target.netloc != host:
                    raise ValueError("Недопустимый конечный адрес")
                data = response.read(cap + 1)
            if len(data) > cap:
                raise ValueError("Размер источника превышает предел")
            temporary = path.with_suffix(".tmp")
            temporary.write_bytes(data)
            temporary.replace(path)
            return path
        except OSError:
            if attempt == 2:
                raise
            time.sleep(2 ** attempt)

def prepare(row, output, cache):
    page = str(int(row["pageId"]))
    url = "https://commons.wikimedia.org/w/api.php?" + urlencode(
        dict(action="query", pageids=page, prop="imageinfo", iiprop="url|extmetadata|mime", format="json"))
    payload = json.loads(fetch(url, "commons.wikimedia.org", 500_000, cache).read_bytes())
    node = payload["query"]["pages"][page]
    image = node["imageinfo"][0]
    meta = image["extmetadata"]
    if image.get("mime") not in {"image/jpeg", "image/png", "image/webp"}:
        raise ValueError("Формат оригинала не поддерживается")
    license_code = LICENSES.get(meta.get("LicenseShortName", {}).get("value"))
    if not license_code:
        raise ValueError("Лицензия не входит в список распространения")
    author = html.unescape(re.sub("<[^>]+>", "", meta["Artist"]["value"])).strip()
    if not author:
        raise ValueError("Автор не указан")
    source = image["url"].split("?")[0]
    original = fetch(source, "upload.wikimedia.org", 16_000_000, cache)
    name = f"commons-{page}.webp"
    with Image.open(original) as decoded:
        if decoded.width * decoded.height > 32_000_000 or getattr(decoded, "is_animated", False):
            raise ValueError("Неподдерживаемые параметры оригинала")
        photo = ImageOps.exif_transpose(decoded).convert("RGB")
        photo.thumbnail((1024, 1024))
        photo.save(output / name, format="WEBP", quality=83)
    return dict(articleId=row["articleId"], file=name, author=author, sourceUrl=f"https://commons.wikimedia.org/?curid={page}",
                originalUrl=source, license=license_code, licenseUrl=meta["LicenseUrl"]["value"].replace("http://creativecommons.org/", "https://creativecommons.org/", 1),
                description=row["description"], transformations="Ориентация EXIF, длинная сторона до 1024 px, WebP, метаданные удалены.",
                identityReviewed=row["reviewed"] == "yes", additional=row["role"] == "gallery")

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("review", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    cache = args.output / "cache"
    cache.mkdir(exist_ok=True)
    success, errors = [], []
    with args.review.open(encoding="utf-8", newline="") as stream:
        for row in csv.DictReader(stream, delimiter="\t"):
            try:
                success.append(prepare(row, args.output, cache))
            except Exception as exc:
                errors.append({"pageId": row.get("pageId"), "reason": str(exc)})
    (args.output / "manifest.json").write_text(json.dumps(success, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    (args.output / "errors.json").write_text(json.dumps(errors, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"Фото в очереди: {len(success)}. Ошибки: {len(errors)}.")

if __name__ == "__main__":
    main()
