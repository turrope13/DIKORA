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
from urllib.request import Request, build_opener, HTTPRedirectHandler

from PIL import Image, ImageOps
from photo_policy import valid_license_url

LICENSES = {"CC0": "CC0-1.0", "CC BY 4.0": "CC-BY-4.0", "CC BY-SA 4.0": "CC-BY-SA-4.0",
            "CC BY 3.0": "CC-BY-3.0", "CC BY-SA 3.0": "CC-BY-SA-3.0"}
USER_AGENT = "DIKORA-Knowledge/2 (github.com/turrope13/DIKORA)"

def approved_url(url, host):
    parsed = urlsplit(url)
    return parsed.scheme == "https" and parsed.netloc == host

class SameHostRedirect(HTTPRedirectHandler):
    def __init__(self, host):
        super().__init__()
        self.host = host

    def redirect_request(self, req, fp, code, msg, headers, newurl):
        if not approved_url(newurl, self.host):
            raise ValueError("Перенаправление за пределы разрешённого сервера Wikimedia")
        return super().redirect_request(req, fp, code, msg, headers, newurl)

def page_selector(row):
    page_id = (row.get("pageId") or "").strip()
    title = (row.get("fileTitle") or "").strip()
    if bool(page_id) == bool(title):
        raise ValueError("Укажи либо pageId, либо fileTitle")
    if page_id:
        if not re.fullmatch(r"[1-9][0-9]{0,15}", page_id):
            raise ValueError("Некорректный pageId")
        return {"pageids": page_id}
    if not title.startswith("File:") or len(title) > 250 or any(c in title for c in "|\r\n"):
        raise ValueError("Некорректное название файла Commons")
    return {"titles": title}

def fetch(url, host, cap, cache):
    path = cache / (hashlib.sha256(url.encode()).hexdigest() + ".download")
    if not approved_url(url, host):
        raise ValueError("Ожидался адрес Wikimedia по HTTPS")
    if path.exists():
        if path.stat().st_size > cap:
            raise ValueError("Размер сохранённого источника превышает предел")
        return path
    opener = build_opener(SameHostRedirect(host))
    for attempt in range(3):
        try:
            with opener.open(Request(url, headers={"User-Agent": USER_AGENT}), timeout=20) as response:
                if not approved_url(response.geturl(), host):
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
    selector = page_selector(row)
    if row.get("role") not in {"cover", "gallery"} or row.get("reviewed") not in {"yes", "no"}:
        raise ValueError("Некорректная роль или отметка проверки")
    url = "https://commons.wikimedia.org/w/api.php?" + urlencode(
        dict(action="query", **selector, prop="imageinfo", iiprop="url|extmetadata|mime", format="json"))
    payload = json.loads(fetch(url, "commons.wikimedia.org", 500_000, cache).read_bytes())
    pages = payload["query"]["pages"]
    if len(pages) != 1:
        raise ValueError("Источник не разрешился в единственный файл")
    page, node = next(iter(pages.items()))
    if not re.fullmatch(r"[1-9][0-9]{0,15}", page) or node.get("ns") != 6 or "missing" in node:
        raise ValueError("Файл Commons не найден")
    if selector.get("pageids") and page != selector["pageids"]:
        raise ValueError("Получен другой pageId")
    if selector.get("titles") and node.get("title", "").replace("_", " ") != selector["titles"].replace("_", " "):
        raise ValueError("Получено другое название файла")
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
    if row.get("expectedLicense") and license_code != row["expectedLicense"]:
        raise ValueError("Лицензия изменилась: требуется повторная проверка")
    if row.get("expectedAuthor") and author != row["expectedAuthor"]:
        raise ValueError("Авторство изменилось: требуется повторная проверка")
    license_url = meta["LicenseUrl"]["value"].replace("http://creativecommons.org/", "https://creativecommons.org/", 1)
    if not valid_license_url(license_code, license_url):
        raise ValueError("Ссылка не соответствует разрешённой лицензии")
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
                originalUrl=source, license=license_code, licenseUrl=license_url,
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
                errors.append({"articleId": row.get("articleId"), "pageId": row.get("pageId"),
                               "fileTitle": row.get("fileTitle"), "reason": str(exc)})
    (args.output / "manifest.json").write_text(json.dumps(success, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    (args.output / "errors.json").write_text(json.dumps(errors, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"Фото в очереди: {len(success)}. Ошибки: {len(errors)}.")

if __name__ == "__main__":
    main()
