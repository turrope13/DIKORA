"""Photo metadata contract shared by staging, import and offline CI audit."""
import re
from urllib.parse import urlsplit

LICENSE_PATHS = {
    "CC0-1.0": "/publicdomain/zero/1.0",
    "CC-BY-3.0": "/licenses/by/3.0",
    "CC-BY-4.0": "/licenses/by/4.0",
    "CC-BY-SA-3.0": "/licenses/by-sa/3.0",
    "CC-BY-SA-4.0": "/licenses/by-sa/4.0",
}
MAX_PHOTOS_PER_ARTICLE = 32

def safe_https(value):
    if not isinstance(value, str) or not value or any(c.isspace() or ord(c) < 32 for c in value):
        return False
    try:
        url = urlsplit(value)
        return (url.scheme == "https" and bool(url.hostname)
                and url.username is None and url.password is None
                and url.port in (None, 443))
    except ValueError:
        return False

def valid_license_url(code, value):
    if not isinstance(code, str) or code not in LICENSE_PATHS or not safe_https(value):
        return False
    url = urlsplit(value)
    return (url.hostname == "creativecommons.org"
            and "?" not in value and "#" not in value
            and re.fullmatch(re.escape(LICENSE_PATHS[code]) + r"(?:/deed\.[a-zA-Z-]+)?/?", url.path) is not None)
