import unittest
from photo_policy import LICENSE_PATHS, safe_https, valid_license_url

class PhotoPolicyTest(unittest.TestCase):
    def test_allowed_license_versions(self):
        for code, path in LICENSE_PATHS.items():
            with self.subTest(code=code):
                self.assertTrue(valid_license_url(code, "https://creativecommons.org" + path))
                self.assertTrue(valid_license_url(code, "https://creativecommons.org" + path + "/deed.en"))

    def test_rejects_wrong_license_and_untrusted_url(self):
        for url in (
            "https://creativecommons.org/licenses/by-sa/4.0",
            "https://creativecommons.org/licenses/by/3.0",
            "https://creativecommons.org/licenses/by/4.0?",
            "https://creativecommons.org/licenses/by/4.0#",
            "https://creativecommons.org:8443/licenses/by/4.0",
            "https://creativecommons.org@example.org/licenses/by/4.0",
            "https://creativecommons.org/licenses/by/4.0/deed.en/extra",
        ):
            with self.subTest(url=url):
                self.assertFalse(valid_license_url("CC-BY-4.0", url))
        self.assertFalse(valid_license_url("CC-BY-NC-4.0", "https://creativecommons.org/licenses/by-nc/4.0"))

    def test_rejects_whitespace_and_credentials(self):
        for url in (" https://example.org/a", "https://example.org/a\n",
                    "https://example.org/a b", "https://user@example.org/a"):
            self.assertFalse(safe_https(url))
        self.assertTrue(safe_https("https://example.org/a%20b"))

if __name__ == "__main__":
    unittest.main()
