"""Offline regression checks for Commons staging."""
import unittest
from urllib.request import Request
from fetch_commons import approved_url, page_selector, SameHostRedirect

class CommonsStagingTest(unittest.TestCase):
    def test_numeric_id_and_title(self):
        self.assertEqual(page_selector({"pageId": "123"}), {"pageids": "123"})
        self.assertEqual(page_selector({"fileTitle": "File:Esox Lucius.jpg"}), {"titles": "File:Esox Lucius.jpg"})

    def test_invalid_or_ambiguous_source(self):
        for row in ({}, {"pageId": "-1"}, {"pageId": "01"},
                    {"fileTitle": "File:A|File:B"}, {"fileTitle": "https://example.org"},
                    {"pageId": "1", "fileTitle": "File:A.jpg"}):
            with self.subTest(row=row), self.assertRaises(ValueError):
                page_selector(row)

    def test_redirect_cannot_leave_wikimedia(self):
        host = "upload.wikimedia.org"
        handler = SameHostRedirect(host)
        req = Request("https://upload.wikimedia.org/a")
        for url in ("http://upload.wikimedia.org/b", "https://example.org/b",
                    "https://upload.wikimedia.org@example.org/b",
                    "https://upload.wikimedia.org:8443/b"):
            with self.subTest(url=url), self.assertRaises(ValueError):
                handler.redirect_request(req, None, 302, "Found", {}, url)
        self.assertTrue(approved_url("https://upload.wikimedia.org/b", host))
        self.assertEqual(handler.redirect_request(req, None, 302, "Found", {}, "https://upload.wikimedia.org/b").full_url,
                         "https://upload.wikimedia.org/b")

if __name__ == "__main__":
    unittest.main()
