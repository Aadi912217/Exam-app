import gzip
import json
import tempfile
import unittest
from pathlib import Path

from compile_pack import compile_pack, normalized_stem_sha256, rollback_pack

CATALOG_PATH = Path(__file__).resolve().parents[2] / "app/src/main/assets/seed/catalog_seed_v1.json"


def make_question(
    question_id: str = "q_test_001",
    statement: str = "What is the capital of Pakistan?",
    subject_id: str = "pak_studies",
    topic_id: str = "pak_geography",
    verification_status: str = "VERIFIED",
    publication_status: str = "PUBLISHED",
    is_ai_draft: bool = False,
    ai_reviewed_by_human: bool = True,
    effective_date: int | None = None,
    published_date: int | None = None,
    review_due_date: int | None = None,
) -> dict:
    q = {
        "questionId": question_id,
        "statement": statement,
        "options": [
            {"optionId": "a", "label": "A", "text": "Islamabad", "orderIndex": 0},
            {"optionId": "b", "label": "B", "text": "Karachi", "orderIndex": 1},
            {"optionId": "c", "label": "C", "text": "Lahore", "orderIndex": 2},
            {"optionId": "d", "label": "D", "text": "Peshawar", "orderIndex": 3},
        ],
        "correctOptionId": "a",
        "explanation": "Islamabad became the capital city of Pakistan.",
        "distractorExplanation": "Karachi was the first capital, Lahore and Peshawar are provincial capitals.",
        "subjectId": subject_id,
        "topicId": topic_id,
        "difficulty": "EASY",
        "language": "en",
        "sourceReference": "Pakistan Survey Handbook Ch. 1",
        "sourceTitle": "Federal Reference Atlas",
        "verificationStatus": verification_status,
        "publicationStatus": publication_status,
        "contentVersion": 1,
        "createdAtEpochMs": 1733600000000,
        "isAiDraft": is_ai_draft,
        "aiReviewedByHuman": ai_reviewed_by_human,
        "associatedExamMappings": [
            {
                "examId": "fpsc_general_recruitment",
                "mappingType": "PRIMARY",
                "sourceReference": "FPSC Syllabus General Ability",
            }
        ],
    }
    if effective_date is not None:
        q["effectiveDateEpochMs"] = effective_date
    if published_date is not None:
        q["publishedAtEpochMs"] = published_date
    if review_due_date is not None:
        q["reviewDueAtEpochMs"] = review_due_date
    return q


def make_blueprint(
    blueprint_id: str = "bp_test_001",
    verification_status: str = "VERIFIED_PUBLIC_PATTERN",
    publication_status: str = "PUBLISHED",
) -> dict:
    return {
        "blueprintId": blueprint_id,
        "examId": "fpsc_general_recruitment",
        "authorityId": "fpsc",
        "title": "FPSC Practice Simulation",
        "description": "Balanced simulation blueprint with source note.",
        "blueprintType": "OFFICIAL_PATTERN",
        "verificationStatus": verification_status,
        "publicationStatus": publication_status,
        "durationSeconds": 3600,
        "totalQuestions": 20,
        "defaultPositiveMarks": "1.00",
        "defaultNegativeMarks": "0.00",
        "unattemptedMarks": "0.00",
        "contentVersion": 1,
        "createdAtEpochMs": 1733600000000,
        "updatedAtEpochMs": 1733600000000,
        "sources": [
            {
                "sourceId": "src_1",
                "sourceTitle": "FPSC General Recruitment Circular",
                "issuingAuthority": "FPSC",
                "officialUrl": "https://www.fpsc.gov.pk",
                "verificationDateEpochMs": 1733600000000,
                "applicableExamNote": "Screening paper outline.",
            }
        ],
        "sections": [
            {
                "sectionId": "sec_1",
                "orderIndex": 0,
                "title": "Pakistan Studies",
                "questionCount": 20,
                "positiveMarks": "1.00",
                "negativeMarks": "0.00",
                "unattemptedMarks": "0.00",
                "filterSubjectIds": ["pak_studies"],
            }
        ],
    }


class CompilePackTests(unittest.TestCase):
    def test_normalized_stem_sha256_ignores_case_and_whitespace(self) -> None:
        self.assertEqual(
            normalized_stem_sha256("  What is   Pakistan's\ncapital? "),
            normalized_stem_sha256("what is pakistan's capital?"),
        )

    def test_compile_combined_pack_reproducible_and_version_rollback(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            out_dir = root / "packs"
            manifest_path = root / "packs/catalog_manifest.json"
            src_v1 = root / "src_v1.json"
            src_v1.write_text(
                json.dumps(
                    {
                        "packId": "pack_fpsc_pak",
                        "seedVersion": 1,
                        "packTier": "PRODUCTION",
                        "questions": [make_question()],
                        "blueprints": [make_blueprint()],
                    }
                ),
                encoding="utf-8",
            )

            res1 = compile_pack(
                catalog_path=CATALOG_PATH,
                source_path=src_v1,
                output_dir=out_dir,
                manifest_path=manifest_path,
                base_url="https://gen-lang-client-0115949129.web.app/packs",
                title="FPSC Pak Studies",
                description="Verified MCQ and simulation pack.",
                min_app_version_code=2,
                source_revision=10,
                changelog="Initial release",
                now_ms=1765000000000,
            )
            self.assertEqual(res1["packType"], "COMBINED")
            self.assertEqual(res1["acceptedQuestions"], 1)
            self.assertEqual(res1["acceptedBlueprints"], 1)
            self.assertEqual(len(res1["sha256"]), 64)
            self.assertGreater(res1["uncompressedSizeBytes"], res1["sizeBytes"])

            # Verify archive cannot be silently overwritten without force_overwrite=True
            with self.assertRaises(FileExistsError):
                compile_pack(
                    catalog_path=CATALOG_PATH,
                    source_path=src_v1,
                    output_dir=out_dir,
                    manifest_path=manifest_path,
                    base_url="https://gen-lang-client-0115949129.web.app/packs",
                    title="FPSC Pak Studies",
                    description="Overwrite attempt",
                )

            # Publish v2
            src_v2 = root / "src_v2.json"
            src_v2.write_text(
                json.dumps(
                    {
                        "packId": "pack_fpsc_pak",
                        "seedVersion": 2,
                        "packTier": "PRODUCTION",
                        "questions": [
                            make_question(),
                            make_question(
                                question_id="q_test_002",
                                statement="Which mountain range separates Pakistan and China?",
                            ),
                        ],
                        "blueprints": [make_blueprint()],
                    }
                ),
                encoding="utf-8",
            )
            res2 = compile_pack(
                catalog_path=CATALOG_PATH,
                source_path=src_v2,
                output_dir=out_dir,
                manifest_path=manifest_path,
                base_url="https://gen-lang-client-0115949129.web.app/packs",
                title="FPSC Pak Studies",
                description="Updated v2 pack.",
                source_revision=11,
                now_ms=1765000005000,
            )
            self.assertEqual(res2["packVersion"], 2)

            # Verify gzip payload is valid JSON matching CompiledContentPackDto
            decompressed = json.loads(gzip.decompress(Path(res2["outputFile"]).read_bytes()).decode("utf-8"))
            self.assertEqual(len(decompressed["questions"]), 2)
            self.assertEqual(decompressed["sourceRevision"], 11)

            # Roll back to v1 cleanly
            rb = rollback_pack(manifest_path, "pack_fpsc_pak", 1)
            self.assertEqual(rb["rolledBackToVersion"], 1)
            self.assertEqual(rb["sha256"], res1["sha256"])
            self.assertEqual(rb["packStatus"], "ROLLED_BACK")

    def test_rejects_draft_unreviewed_ai_and_incomplete_current_affairs(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            out_dir = root / "packs"
            manifest_path = root / "packs/catalog_manifest.json"

            # Draft rejected
            draft_src = root / "draft.json"
            draft_src.write_text(
                json.dumps(
                    {
                        "packId": "pack_bad",
                        "seedVersion": 1,
                        "packTier": "PRODUCTION",
                        "questions": [make_question(verification_status="DRAFT", publication_status="UNPUBLISHED")],
                    }
                ),
                encoding="utf-8",
            )
            with self.assertRaises(ValueError):
                compile_pack(
                    CATALOG_PATH,
                    draft_src,
                    out_dir,
                    manifest_path,
                    "https://example.web.app/packs",
                    "Bad",
                    "Draft",
                )

            # Unreviewed AI draft rejected
            ai_src = root / "ai.json"
            ai_src.write_text(
                json.dumps(
                    {
                        "packId": "pack_ai",
                        "seedVersion": 1,
                        "packTier": "PRODUCTION",
                        "questions": [make_question(is_ai_draft=True, ai_reviewed_by_human=False)],
                    }
                ),
                encoding="utf-8",
            )
            with self.assertRaises(ValueError):
                compile_pack(
                    CATALOG_PATH,
                    ai_src,
                    out_dir,
                    manifest_path,
                    "https://example.web.app/packs",
                    "AI",
                    "Unreviewed",
                )

            # Current affairs without dates rejected
            ca_src = root / "ca.json"
            ca_src.write_text(
                json.dumps(
                    {
                        "packId": "pack_ca",
                        "seedVersion": 1,
                        "packTier": "PRODUCTION",
                        "questions": [
                            make_question(subject_id="current_affairs", topic_id="ca_pakistan_dev")
                        ],
                    }
                ),
                encoding="utf-8",
            )
            with self.assertRaises(ValueError):
                compile_pack(
                    CATALOG_PATH,
                    ca_src,
                    out_dir,
                    manifest_path,
                    "https://example.web.app/packs",
                    "CA",
                    "Missing Dates",
                )


if __name__ == "__main__":
    unittest.main()
