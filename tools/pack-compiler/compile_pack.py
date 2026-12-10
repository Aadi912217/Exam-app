#!/usr/bin/env python3
"""CadrePrep Offline Content Pack Compiler.

Validates verified/published source question & mock-blueprint packs against
catalog_seed_v1.json, excludes or rejects development/unverified/unpublished/
duplicate/unreviewed-AI/incomplete-Current-Affairs items, compresses output to
deterministic `.json.gz`, computes SHA-256 + compressed/uncompressed sizes,
protects versioned archives against accidental overwrite, and updates
hosting/public/packs/catalog_manifest.json with release & rollback history.
"""

import argparse
import gzip
import hashlib
import json
import re
import sys
import time
from pathlib import Path
from typing import Any

ALLOWED_PACK_TYPES = {"QUESTIONS", "MOCK_BLUEPRINTS", "COMBINED"}
ALLOWED_DIFFICULTIES = {"EASY", "MEDIUM", "HARD"}
ALLOWED_BP_TYPES = {"OFFICIAL_PATTERN", "OFFICIAL_VERIFIED", "PRACTICE_SIMULATION"}
ALLOWED_BP_VERIFICATIONS = {
    "VERIFIED",
    "VERIFIED_PUBLIC_PATTERN",
    "PRACTICE_SIMULATION",
}


def normalized_stem_sha256(statement: str) -> str:
    normalized = re.sub(r"\s+", " ", statement.strip().lower())
    return hashlib.sha256(normalized.encode("utf-8")).hexdigest()


def _validate_questions(
    questions: list[dict[str, Any]],
    subjects: dict[str, dict[str, Any]],
    topics: dict[str, dict[str, Any]],
    exam_ids: set[str],
    allow_filter_skip: bool,
) -> tuple[list[dict[str, Any]], int, set[str], set[str]]:
    seen_ids: set[str] = set()
    seen_stems: set[str] = set()
    accepted: list[dict[str, Any]] = []
    rejected_non_prod = 0
    subjects_covered: set[str] = set()
    exams_covered: set[str] = set()

    for q in questions:
        ver = q.get("verificationStatus")
        pub = q.get("publicationStatus")
        is_ai_draft = bool(q.get("isAiDraft", False))
        ai_reviewed = bool(q.get("aiReviewedByHuman", not is_ai_draft))

        if ver != "VERIFIED" or pub != "PUBLISHED":
            rejected_non_prod += 1
            if not allow_filter_skip:
                raise ValueError(
                    f"Question {q.get('questionId')} is {ver}/{pub}; only VERIFIED/PUBLISHED allowed."
                )
            continue

        if is_ai_draft and not ai_reviewed:
            rejected_non_prod += 1
            if not allow_filter_skip:
                raise ValueError(
                    f"Question {q.get('questionId')} is an AI draft without human review approval."
                )
            continue

        qid = str(q.get("questionId", "")).strip()
        if not qid or qid in seen_ids:
            raise ValueError(f"Duplicate or blank questionId: {qid}")
        seen_ids.add(qid)

        for req_text in ("statement", "explanation", "distractorExplanation", "sourceReference", "sourceTitle"):
            if not str(q.get(req_text, "")).strip():
                raise ValueError(f"Question {qid} has blank {req_text}")

        difficulty = str(q.get("difficulty", "")).strip()
        if difficulty not in ALLOWED_DIFFICULTIES:
            raise ValueError(f"Question {qid} has invalid difficulty '{difficulty}'")

        stem_hash = normalized_stem_sha256(q["statement"])
        if stem_hash in seen_stems:
            raise ValueError(f"Duplicate normalized stem at {qid}")
        seen_stems.add(stem_hash)

        options = q.get("options", [])
        if len(options) != 4:
            raise ValueError(f"Question {qid} must have exactly 4 options")
        opt_ids = {o.get("optionId") for o in options}
        if len(opt_ids) != 4 or None in opt_ids or q.get("correctOptionId") not in opt_ids:
            raise ValueError(f"Invalid option IDs in {qid}")
        if {o.get("orderIndex") for o in options} != {0, 1, 2, 3}:
            raise ValueError(f"Options orderIndex must be 0..3 in {qid}")
        if any(not str(o.get("text", "")).strip() for o in options):
            raise ValueError(f"Blank option text in {qid}")

        subj_id = str(q.get("subjectId", ""))
        topic_id = str(q.get("topicId", ""))
        if subj_id not in subjects:
            raise ValueError(f"Unknown subjectId {subj_id} in {qid}")
        if topic_id not in topics or topics[topic_id]["subjectId"] != subj_id:
            raise ValueError(f"Invalid topicId {topic_id} for subject {subj_id} in {qid}")
        subjects_covered.add(subj_id)

        if subjects[subj_id].get("supportsTemporalExpiry", False) or bool(q.get("isCurrentAffairs", False)):
            if (
                q.get("effectiveDateEpochMs") is None
                or q.get("publishedAtEpochMs") is None
                or q.get("reviewDueAtEpochMs") is None
            ):
                raise ValueError(f"Temporal Current Affairs question {qid} missing required dates")

        for mapping in q.get("associatedExamMappings", []):
            ex_id = mapping.get("examId")
            if ex_id not in exam_ids:
                raise ValueError(f"Unknown examId {ex_id} in {qid}")
            if not str(mapping.get("sourceReference", "")).strip():
                raise ValueError(f"Blank exam mapping sourceReference in {qid}")
            exams_covered.add(ex_id)

        accepted.append(q)

    return accepted, rejected_non_prod, subjects_covered, exams_covered


def _validate_blueprints(
    blueprints: list[dict[str, Any]],
    subjects: dict[str, dict[str, Any]],
    topics: dict[str, dict[str, Any]],
    exam_ids: set[str],
    allow_filter_skip: bool,
) -> tuple[list[dict[str, Any]], int, set[str], set[str]]:
    seen_ids: set[str] = set()
    accepted: list[dict[str, Any]] = []
    rejected = 0
    subjects_covered: set[str] = set()
    exams_covered: set[str] = set()

    for bp in blueprints:
        ver = bp.get("verificationStatus")
        pub = bp.get("publicationStatus")
        if ver not in ALLOWED_BP_VERIFICATIONS or pub != "PUBLISHED":
            rejected += 1
            if not allow_filter_skip:
                raise ValueError(
                    f"Blueprint {bp.get('blueprintId')} is {ver}/{pub}; ineligible for public pack."
                )
            continue

        bid = str(bp.get("blueprintId", "")).strip()
        if not bid or bid in seen_ids:
            raise ValueError(f"Duplicate or blank blueprintId: {bid}")
        seen_ids.add(bid)

        for req_text in ("title", "description", "defaultPositiveMarks", "defaultNegativeMarks", "unattemptedMarks"):
            if not str(bp.get(req_text, "")).strip():
                raise ValueError(f"Blueprint {bid} has blank {req_text}")

        bp_type = str(bp.get("blueprintType", "OFFICIAL_PATTERN"))
        if bp_type not in ALLOWED_BP_TYPES:
            raise ValueError(f"Blueprint {bid} has invalid blueprintType '{bp_type}'")

        if int(bp.get("durationSeconds", 0)) <= 0 or int(bp.get("totalQuestions", 0)) <= 0:
            raise ValueError(f"Blueprint {bid} must have positive durationSeconds and totalQuestions")

        if bp.get("examId"):
            if bp["examId"] not in exam_ids:
                raise ValueError(f"Blueprint {bid} references unknown examId {bp['examId']}")
            exams_covered.add(bp["examId"])

        sources = bp.get("sources", [])
        if bp_type in {"OFFICIAL_PATTERN", "OFFICIAL_VERIFIED"} and not sources:
            raise ValueError(f"Official-pattern blueprint {bid} requires at least 1 official source")
        for s in sources:
            if not str(s.get("sourceTitle", "")).strip() or not str(s.get("issuingAuthority", "")).strip():
                raise ValueError(f"Blueprint {bid} has source with blank title or authority")
            if not str(s.get("officialUrl", "")).startswith("https://"):
                raise ValueError(f"Blueprint {bid} source officialUrl must start with https://")

        sections = bp.get("sections", [])
        if not sections:
            raise ValueError(f"Blueprint {bid} must contain at least 1 section")

        total_section_questions = 0
        for sec in sections:
            q_cnt = int(sec.get("questionCount", 0))
            if q_cnt <= 0:
                raise ValueError(f"Blueprint {bid} section {sec.get('sectionId')} must have questionCount > 0")
            total_section_questions += q_cnt
            for sid in sec.get("filterSubjectIds", []):
                if sid not in subjects:
                    raise ValueError(f"Blueprint {bid} section references unknown subject {sid}")
                subjects_covered.add(sid)
            if sec.get("filterTopicId"):
                tid = sec["filterTopicId"]
                if tid not in topics:
                    raise ValueError(f"Blueprint {bid} section references unknown topic {tid}")
                subjects_covered.add(topics[tid]["subjectId"])
            if sec.get("filterExamId"):
                if sec["filterExamId"] not in exam_ids:
                    raise ValueError(f"Blueprint {bid} section references unknown examId {sec['filterExamId']}")
                exams_covered.add(sec["filterExamId"])

        if total_section_questions != int(bp["totalQuestions"]):
            raise ValueError(
                f"Blueprint {bid} totalQuestions ({bp['totalQuestions']}) != sum of section counts ({total_section_questions})"
            )

        accepted.append(bp)

    return accepted, rejected, subjects_covered, exams_covered


def compile_pack(
    catalog_path: Path,
    source_path: Path,
    output_dir: Path,
    manifest_path: Path,
    base_url: str,
    title: str,
    description: str,
    allow_filter_skip: bool = False,
    min_app_version_code: int = 1,
    source_revision: int = 1,
    changelog: str = "",
    force_overwrite: bool = False,
    now_ms: int | None = None,
) -> dict[str, Any]:
    catalog = json.loads(catalog_path.read_text(encoding="utf-8"))
    source = json.loads(source_path.read_text(encoding="utf-8"))

    pack_tier = source.get("packTier", "DEVELOPMENT_SAMPLE")
    if pack_tier != "PRODUCTION":
        if not allow_filter_skip:
            raise ValueError(
                f"Blocked pack '{source.get('packId')}': packTier '{pack_tier}' is not PRODUCTION."
            )
        return {
            "packId": source.get("packId"),
            "acceptedQuestions": 0,
            "acceptedBlueprints": 0,
            "rejectedNonProduction": len(source.get("questions", [])) + len(source.get("blueprints", [])),
            "blockedTier": pack_tier,
        }

    subjects = {s["subjectId"]: s for s in catalog.get("subjects", [])}
    topics = {t["topicId"]: t for t in catalog.get("topics", [])}
    exam_ids = {e["id"] for e in catalog.get("exams", [])}

    accepted_q, rejected_q, q_subjects, q_exams = _validate_questions(
        questions=source.get("questions", []),
        subjects=subjects,
        topics=topics,
        exam_ids=exam_ids,
        allow_filter_skip=allow_filter_skip,
    )
    accepted_bp, rejected_bp, bp_subjects, bp_exams = _validate_blueprints(
        blueprints=source.get("blueprints", []),
        subjects=subjects,
        topics=topics,
        exam_ids=exam_ids,
        allow_filter_skip=allow_filter_skip,
    )

    if not accepted_q and not accepted_bp:
        raise ValueError(f"Compiled pack {source.get('packId')} produced 0 eligible questions and 0 blueprints.")

    requested_type = source.get("packType")
    if requested_type:
        if requested_type not in ALLOWED_PACK_TYPES:
            raise ValueError(f"Invalid packType '{requested_type}'")
        pack_type = requested_type
    elif accepted_q and accepted_bp:
        pack_type = "COMBINED"
    elif accepted_bp:
        pack_type = "MOCK_BLUEPRINTS"
    else:
        pack_type = "QUESTIONS"

    pack_id = str(source["packId"]).strip()
    if not pack_id:
        raise ValueError("packId must not be blank")
    pack_version = int(source["seedVersion"])
    if pack_version < 1:
        raise ValueError("seedVersion must be >= 1")
    if min_app_version_code < 1:
        raise ValueError("min_app_version_code must be >= 1")
    if source_revision < 1:
        raise ValueError("source_revision must be >= 1")

    timestamp_ms = now_ms if now_ms is not None else int(time.time() * 1000)

    compiled_obj = {
        "schemaVersion": 1,
        "packId": pack_id,
        "packVersion": pack_version,
        "packType": pack_type,
        "title": title,
        "description": description,
        "minAppVersionCode": min_app_version_code,
        "sourceRevision": source_revision,
        "generatedAtEpochMs": timestamp_ms,
        "questions": accepted_q,
        "blueprints": accepted_bp,
    }

    raw_bytes = json.dumps(compiled_obj, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    # Use mtime=0 for deterministic reproducible gzip archive hashing
    gz_bytes = gzip.compress(raw_bytes, compresslevel=9, mtime=0)
    sha256_hex = hashlib.sha256(gz_bytes).hexdigest()

    output_dir.mkdir(parents=True, exist_ok=True)
    filename = f"{pack_id}_v{pack_version}.json.gz"
    out_file = output_dir / filename
    if out_file.exists() and not force_overwrite:
        raise FileExistsError(
            f"Versioned archive already exists at '{out_file}'. Increment seedVersion or pass --force."
        )
    out_file.write_bytes(gz_bytes)

    download_url = f"{base_url.rstrip('/')}/{filename}"
    if not download_url.startswith("https://"):
        raise ValueError(f"base_url must use HTTPS: {download_url}")

    if manifest_path.exists():
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    else:
        manifest = {"schemaVersion": 1, "catalogVersion": 1, "generatedAtEpochMs": timestamp_ms, "packs": []}

    existing_pack = next((p for p in manifest.get("packs", []) if p.get("packId") == pack_id), None)
    prior_versions = list(existing_pack.get("versions", [])) if existing_pack else []
    version_record = {
        "version": pack_version,
        "downloadUrl": download_url,
        "sha256": sha256_hex,
        "sizeBytes": len(gz_bytes),
        "uncompressedSizeBytes": len(raw_bytes),
        "questionCount": len(accepted_q),
        "blueprintCount": len(accepted_bp),
        "minAppVersionCode": min_app_version_code,
        "schemaVersion": 1,
        "sourceRevision": source_revision,
        "packStatus": "PUBLISHED",
        "changelog": changelog or f"Compiled v{pack_version}",
        "publishedAtEpochMs": timestamp_ms,
    }
    updated_versions = [v for v in prior_versions if v.get("version") != pack_version]
    updated_versions.append(version_record)
    updated_versions.sort(key=lambda v: v["version"])

    subjects_covered = sorted(q_subjects | bp_subjects)
    exams_covered = sorted(q_exams | bp_exams)

    entry = {
        "packId": pack_id,
        "title": title,
        "description": description,
        "packType": pack_type,
        "isFree": True,
        "latestVersion": pack_version,
        "downloadUrl": download_url,
        "sha256": sha256_hex,
        "sizeBytes": len(gz_bytes),
        "uncompressedSizeBytes": len(raw_bytes),
        "questionCount": len(accepted_q),
        "blueprintCount": len(accepted_bp),
        "minAppVersionCode": min_app_version_code,
        "schemaVersion": 1,
        "sourceRevision": source_revision,
        "packStatus": "PUBLISHED",
        "subjectsCovered": subjects_covered,
        "examsCovered": exams_covered,
        "versions": updated_versions,
    }

    packs = [p for p in manifest.get("packs", []) if p.get("packId") != pack_id]
    packs.append(entry)
    manifest["catalogVersion"] = int(manifest.get("catalogVersion", 1)) + 1
    manifest["generatedAtEpochMs"] = timestamp_ms
    manifest["packs"] = sorted(packs, key=lambda p: p["packId"])

    manifest_path.parent.mkdir(parents=True, exist_ok=True)
    manifest_path.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")

    return {
        "packId": pack_id,
        "packVersion": pack_version,
        "packType": pack_type,
        "acceptedQuestions": len(accepted_q),
        "acceptedBlueprints": len(accepted_bp),
        "rejectedNonProduction": rejected_q + rejected_bp,
        "outputFile": str(out_file),
        "sha256": sha256_hex,
        "sizeBytes": len(gz_bytes),
        "uncompressedSizeBytes": len(raw_bytes),
        "subjectsCovered": subjects_covered,
        "examsCovered": exams_covered,
    }


def rollback_pack(manifest_path: Path, pack_id: str, target_version: int) -> dict[str, Any]:
    if not manifest_path.exists():
        raise FileNotFoundError(f"Manifest not found at {manifest_path}")
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    target_pack = next((p for p in manifest.get("packs", []) if p.get("packId") == pack_id), None)
    if not target_pack:
        raise ValueError(f"Pack '{pack_id}' not found in manifest")
    version_entry = next(
        (v for v in target_pack.get("versions", []) if int(v.get("version", -1)) == target_version),
        None,
    )
    if not version_entry:
        raise ValueError(f"Target rollback version v{target_version} not recorded for pack '{pack_id}'")

    now_ms = int(time.time() * 1000)
    target_pack["latestVersion"] = int(version_entry["version"])
    target_pack["downloadUrl"] = version_entry["downloadUrl"]
    target_pack["sha256"] = version_entry["sha256"]
    target_pack["sizeBytes"] = version_entry["sizeBytes"]
    target_pack["uncompressedSizeBytes"] = version_entry["uncompressedSizeBytes"]
    target_pack["questionCount"] = version_entry["questionCount"]
    target_pack["blueprintCount"] = version_entry["blueprintCount"]
    target_pack["minAppVersionCode"] = version_entry.get("minAppVersionCode", 1)
    target_pack["sourceRevision"] = version_entry.get("sourceRevision", 1)
    target_pack["packStatus"] = "ROLLED_BACK"

    manifest["catalogVersion"] = int(manifest.get("catalogVersion", 1)) + 1
    manifest["generatedAtEpochMs"] = now_ms
    manifest_path.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")

    return {
        "packId": pack_id,
        "rolledBackToVersion": target_version,
        "downloadUrl": target_pack["downloadUrl"],
        "sha256": target_pack["sha256"],
        "packStatus": target_pack["packStatus"],
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="Compile or roll back verified CadrePrep offline content packs.")
    parser.add_argument("--catalog", help="Path to catalog_seed_v1.json")
    parser.add_argument("--source", help="Path to source question/blueprint pack JSON")
    parser.add_argument("--output-dir", default="hosting/public/packs", help="Output directory for .json.gz")
    parser.add_argument("--manifest", default="hosting/public/packs/catalog_manifest.json", help="Catalog manifest JSON path")
    parser.add_argument("--base-url", help="HTTPS base URL hosting /packs/")
    parser.add_argument("--title", help="Pack display title")
    parser.add_argument("--description", default="", help="Pack summary")
    parser.add_argument("--min-app-version", type=int, default=1, help="Minimum Android appVersionCode required")
    parser.add_argument("--source-revision", type=int, default=1, help="Editorial source revision counter")
    parser.add_argument("--changelog", default="", help="Release changelog summary")
    parser.add_argument("--force", action="store_true", help="Allow overwriting an existing version archive")
    parser.add_argument("--filter-only", action="store_true", help="Skip non-production items cleanly instead of aborting")
    parser.add_argument("--rollback-pack-id", help="Roll back an existing pack ID in manifest instead of compiling")
    parser.add_argument("--rollback-version", type=int, help="Target version to restore on rollback")
    args = parser.parse_args()

    try:
        if args.rollback_pack_id:
            if args.rollback_version is None:
                raise ValueError("--rollback-version is required with --rollback-pack-id")
            summary = rollback_pack(
                manifest_path=Path(args.manifest),
                pack_id=args.rollback_pack_id,
                target_version=args.rollback_version,
            )
            print(json.dumps(summary, indent=2))
            return 0

        for req in ("catalog", "source", "base_url", "title"):
            if not getattr(args, req):
                raise ValueError(f"--{req.replace('_', '-')} is required when compiling a pack")

        summary = compile_pack(
            catalog_path=Path(args.catalog),
            source_path=Path(args.source),
            output_dir=Path(args.output_dir),
            manifest_path=Path(args.manifest),
            base_url=args.base_url,
            title=args.title,
            description=args.description,
            allow_filter_skip=args.filter_only,
            min_app_version_code=args.min_app_version,
            source_revision=args.source_revision,
            changelog=args.changelog,
            force_overwrite=args.force,
        )
        print(json.dumps(summary, indent=2))
        return 0
    except Exception as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
