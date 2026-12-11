import hashlib
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from audit_catalog import audit, https

class AuditCatalogTest(unittest.TestCase):
    def article(self, ident, category="BIRDS", **extra):
        return dict(id=ident, category=category, sourceStatus="NEEDS_VERIFICATION", **extra)

    def test_missing_evidence_is_review_not_integrity_failure(self):
        with TemporaryDirectory() as root:
            result = audit({"revision": 1, "articles": [self.article("bird"), self.article("safety", "SAFETY"), self.article("old", isArchived=True)]}, {}, Path(root))
        self.assertEqual(["safety", "bird"], [r["id"] for r in result["review_queue"]])
        self.assertEqual(2, result["missing_https_source"])
        self.assertEqual([], result["integrity_errors"])

    def test_practical_guides_do_not_require_taxonomic_evidence(self):
        with TemporaryDirectory() as root:
            result = audit({"revision": 1, "articles": [self.article("guide", "GUIDES"), self.article("bird")]}, {}, Path(root))
        queue = {row["id"]: row["reasons"] for row in result["review_queue"]}
        self.assertNotIn("missing_taxonomic_evidence", queue["guide"])
        self.assertIn("missing_taxonomic_evidence", queue["bird"])
        self.assertEqual(1, result["taxon_records_without_evidence"])

    def test_partial_review_without_date_is_reported(self):
        rows = [self.article("bird"), self.article("dated"), self.article("invalid")]
        for row, date in zip(rows, [None, 1796947200000, True]):
            row.update(sourceStatus="PARTIALLY_VERIFIED", verifiedAt=date)
        with TemporaryDirectory() as root:
            result = audit({"revision": 1, "articles": rows}, {}, Path(root))
        queue = {row["id"]: row["reasons"] for row in result["review_queue"]}
        self.assertIn("missing_verification_date", queue["bird"])
        self.assertNotIn("missing_verification_date", queue["dated"])
        self.assertIn("missing_verification_date", queue["invalid"])
        self.assertEqual(2, result["verified_or_partial_without_date"])

    def test_category_coverage_and_priority_review(self):
        rows = [self.article("safety", "SAFETY"), self.article("fungus", "FUNGI"),
                self.article("plant", "PLANTS"), self.article("old", "PLANTS", isArchived=True),
                self.article("bird", sourceUrl="https://example.org/article", evidence=[{"kind": "TAXONOMY"}]),
                self.article("rules", "REGULATIONS", sourceUrl="https://example.org/rules", verifiedAt=1)]
        rows[-1]["sourceStatus"] = "VERIFIED"
        with TemporaryDirectory() as root:
            result = audit({"revision": 1, "articles": rows}, {}, Path(root))
        self.assertEqual(["safety", "fungus", "plant"], [r["id"] for r in result["high_risk_review_queue"]])
        self.assertEqual(3, result["high_risk_review_count"])
        self.assertEqual(1, result["category_coverage"]["PLANTS"]["active"])
        self.assertEqual(1, result["category_coverage"]["BIRDS"]["structured_evidence_present"])
        self.assertEqual(1, result["category_coverage"]["REGULATIONS"]["verified_with_source_and_date"])
        self.assertEqual([], result["integrity_errors"])

    def test_duplicate_identity_is_failure(self):
        with TemporaryDirectory() as root:
            result = audit({"revision": 1, "articles": [self.article("x"), self.article("x")]}, {}, Path(root))
        self.assertTrue(result["integrity_errors"])

    def test_https_rejects_credentials_and_invalid_ports(self):
        for url in (None, "http://example.org", "https://user@example.org", "https://example.org:bad", "https://example.org:81"):
            self.assertFalse(https(url))
        self.assertTrue(https("https://example.org/article"))

    def test_photo_digest_and_credit_binding(self):
        with TemporaryDirectory() as root:
            assets = Path(root)
            directory = assets / "knowledge/photos"
            directory.mkdir(parents=True)
            data = b"fixture photo bytes"
            digest = hashlib.sha256(data).hexdigest()
            path = f"knowledge/photos/{digest}.webp"
            (assets / path).write_bytes(data)
            row = self.article("bird", imageAssetPath=path)
            credit = dict(assetPath=path, sha256=digest, author="Author", license="CC-BY-4.0", description="Bird", transformations="None", sourceUrl="https://example.org/source", originalUrl="https://example.org/image", licenseUrl="https://creativecommons.org/licenses/by/4.0", identityReviewed=True)
            catalog = {"revision": 1, "articles": [row]}
            self.assertEqual([], audit(catalog, {"bird": credit}, assets)["integrity_errors"])
            for bad in (
                {**credit, "license": "All rights reserved"},
                {**credit, "licenseUrl": "https://creativecommons.org/licenses/by-sa/4.0"},
                {**credit, "licenseUrl": "https://creativecommons.org/licenses/by/4.0?x=1"},
                {**credit, "gallery": [credit] * 32},
            ):
                self.assertTrue(audit(catalog, {"bird": bad}, assets)["integrity_errors"])
            (assets / path).write_bytes(b"damaged")
            self.assertTrue(audit(catalog, {"bird": credit}, assets)["integrity_errors"])
            self.assertTrue(audit(catalog, {}, assets)["integrity_errors"])

if __name__ == "__main__":
    unittest.main()
