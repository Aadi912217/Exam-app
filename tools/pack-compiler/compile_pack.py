#!/usr/bin/env python3
"""CadrePrep Offline Content Pack Compiler.

Validates verified/published source question packs against catalog_seed_v1.json,
excludes or rejects any development/unverified/unpublished/duplicate/expired-field-missing
entries, compresses output to .json.gz, computes SHA-256 and byte size, and updates
hosting/public/packs/catalog_manifest.json.
"""

import argparse
import gzip
import hashlib
import json
import os
import re
import sys
import time
from pathlib import Path


def normalized_stem_sha256(statement: str) -> str:
    normalized = re.sub(r"\s+", " ", statement.strip().lower())
    return hashlib.sha256(normalized.encode("utf-8")).hexdigest()


def compile_pack(
    catalog_path: Path,
    source_path: Path,
    output_dir: Path,
    manifest_path: Path,
    base_url: str,
    title: str,
    description: str,
    allow_filter_skip: bool = False,
) -> dict:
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
            "rejectedNonProduction": len(source.get("questions", [])),
            "blockedTier": pack_tier,
        }

    subjects = {s["subjectId"]: s for s in catalog.get("subjects", [])}
    topics = {t["topicId"]: t for t in catalog.get("topics", [])}
    exam_ids = {e["id"] for e in catalog.get("exams", [])}

    seen_ids = set()
    seen_stems = set()
    accepted = []
    rejected_non_prod = 0

    for q in source.get("questions", []):
        ver = q.get("verificationStatus")
        pub = q.get("publicationStatus")
        if ver != "VERIFIED" or pub != "PUBLISHED":
            rejected_non_prod += 1
            if not allow_filter_skip:
                raise ValueError(
                    f"Question {q.get('questionId')} is {ver}/{pub}; only VERIFIED/PUBLISHED allowed."
                )
            continue

        qid = q.get("questionId", "").strip()
        if not qid or qid in seen_ids:
            raise ValueError(f"Duplicate or blank questionId: {qid}")
        seen_ids.add(qid)

        for req_text in ("statement", "explanation", "distractorExplanation", "sourceReference", "sourceTitle"):
            if not str(q.get(req_text, "")).strip():
                raise ValueError(f"Question {qid} has blank {req_text}")

        stem_hash = normalized_stem_sha256(q["statement"])
        if stem_hash in seen_stems:
            raise ValueError(f"Duplicate normalized stem at {qid}")
        seen_stems.add(stem_hash)

        options = q.get("options", [])
        if len(options) != 4:
            raise ValueError(f"Question {qid} must have exactly 4 options")
        opt_ids = {o["optionId"] for o in options}
        if len(opt_ids) != 4 or q.get("correctOptionId") not in opt_ids:
            raise ValueError(f"Invalid option IDs in {qid}")
        if {o["orderIndex"] for o in options} != {0, 1, 2, 3}:
            raise ValueError(f"Options orderIndex must be 0..3 in {qid}")

        subj_id = q.get("subjectId")
        topic_id = q.get("topicId")
        if subj_id not in subjects:
            raise ValueError(f"Unknown subjectId {subj_id} in {qid}")
        if topic_id not in topics or topics[topic_id]["subjectId"] != subj_id:
            raise ValueError(f"Invalid topicId {topic_id} for subject {subj_id} in {qid}")

        if subjects[subj_id].get("supportsTemporalExpiry", False):
            if (
                q.get("effectiveDateEpochMs") is None
                or q.get("publishedAtEpochMs") is None
                or q.get("reviewDueAtEpochMs") is None
            ):
                raise ValueError(f"Temporal Current Affairs question {qid} missing required dates")

        for mapping in q.get("associatedExamMappings", []):
            if mapping.get("examId") not in exam_ids:
                raise ValueError(f"Unknown examId {mapping.get('examId')} in {qid}")
            if not str(mapping.get("sourceReference", "")).strip():
                raise ValueError(f"Blank exam mapping sourceReference in {qid}")

        accepted.append(q)

    if not accepted:
        raise ValueError(f"Compiled pack {source['packId']} produced 0 eligible questions.")

    pack_id = source["packId"]
    pack_version = int(source["seedVersion"])
    now_ms = int(time.time() * 1000)

    compiled_obj = {
        "schemaVersion": 1,
        "packId": pack_id,
        "packVersion": pack_version,
        "packType": "QUESTIONS",
        "title": title,
        "description": description,
        "generatedAtEpochMs": now_ms,
        "questions": accepted,
        "blueprints": [],
    }

    raw_bytes = json.dumps(compiled_obj, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    gz_bytes = gzip.compress(raw_bytes, compresslevel=9)
    sha256_hex = hashlib.sha256(gz_bytes).hexdigest()

    output_dir.mkdir(parents=True, exist_ok=True)
    filename = f"{pack_id}_v{pack_version}.json.gz"
    out_file = output_dir / filename
    out_file.write_bytes(gz_bytes)

    download_url = f"{base_url.rstrip('/')}/{filename}"
    if not download_url.startswith("https://"):
        raise ValueError(f"base_url must use HTTPS: {download_url}")

    if manifest_path.exists():
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    else:
        manifest = {"schemaVersion": 1, "catalogVersion": 1, "generatedAtEpochMs": now_ms, "packs": []}

    entry = {
        "packId": pack_id,
        "title": title,
        "description": description,
        "packType": "QUESTIONS",
        "isFree": True,
        "latestVersion": pack_version,
        "downloadUrl": download_url,
        "sha256": sha256_hex,
        "sizeBytes": len(gz_bytes),
        "questionCount": len(accepted),
        "blueprintCount": 0,
    }

    packs = [p for p in manifest.get("packs", []) if p.get("packId") != pack_id]
    packs.append(entry)
    manifest["catalogVersion"] = int(manifest.get("catalogVersion", 1)) + 1
    manifest["generatedAtEpochMs"] = now_ms
    manifest["packs"] = sorted(packs, key=lambda p: p["packId"])

    manifest_path.parent.mkdir(parents=True, exist_ok=True)
    manifest_path.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")

    return {
        "packId": pack_id,
        "packVersion": pack_version,
        "acceptedQuestions": len(accepted),
        "rejectedNonProduction": rejected_non_prod,
        "outputFile": str(out_file),
        "sha256": sha256_hex,
        "sizeBytes": len(gz_bytes),
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="Compile verified CadrePrep offline content packs.")
    parser.add_argument("--catalog", required=True, help="Path to catalog_seed_v1.json")
    parser.add_argument("--source", required=True, help="Path to source question pack JSON")
    parser.add_argument("--output-dir", default="hosting/public/packs", help="Output directory for .json.gz")
    parser.add_argument("--manifest", default="hosting/public/packs/catalog_manifest.json", help="Catalog manifest JSON path")
    parser.add_argument("--base-url", required=True, help="HTTPS base URL hosting /packs/")
    parser.add_argument("--title", required=True, help="Pack display title")
    parser.add_argument("--description", default="", help="Pack summary")
    parser.add_argument("--filter-only", action="store_true", help="Skip non-production items cleanly instead of aborting")
    args = parser.parse_args()

    try:
        summary = compile_pack(
            catalog_path=Path(args.catalog),
            source_path=Path(args.source),
            output_dir=Path(args.output_dir),
            manifest_path=Path(args.manifest),
            base_url=args.base_url,
            title=args.title,
            description=args.description,
            allow_filter_skip=args.filter_only,
        )
        print(json.dumps(summary, indent=2))
        return 0
    except Exception as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
