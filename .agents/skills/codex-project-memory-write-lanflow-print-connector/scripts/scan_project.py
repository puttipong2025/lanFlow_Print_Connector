#!/usr/bin/env python3
"""Print a compact, read-only inventory of the Android Connector and its vault."""

from __future__ import annotations

import argparse
import json
import re
from pathlib import Path


MARKERS = {
    "android_build": ["settings.gradle.kts", "build.gradle.kts", "app/build.gradle.kts", "gradlew.bat"],
    "android_manifest": ["app/src/main/AndroidManifest.xml"],
    "print_contract": ["contracts/print-job-v1.schema.json", "contracts/fixtures"],
    "unit_tests": ["app/src/test", "app/src/androidTest"],
    "project_memory": ["AGENTS.md", ".agents/skills"],
}
SKIP_DIRS = {".git", ".gradle", ".idea", "build", "node_modules", "__pycache__"}
MEMORY_ROOTS = {"20_Projects", "30_Areas", "40_Brain", "50_Wiki"}


def existing(root: Path, candidates: list[str]) -> list[str]:
    return [item for item in candidates if (root / item).exists()]


def walk_files(root: Path, pattern: str) -> list[Path]:
    return [path for path in root.rglob(pattern) if not any(part in SKIP_DIRS for part in path.parts)]


def scalar(text: str, key: str) -> str:
    match = re.search(rf"(?m)^{re.escape(key)}:\s*['\"]?([^'\"\r\n]+)", text)
    return match.group(1).strip() if match else ""


def gradle_value(text: str, key: str) -> str | None:
    match = re.search(rf"\b{re.escape(key)}\s*=\s*['\"]?([^'\"\s]+)", text)
    return match.group(1) if match else None


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", required=True, type=Path)
    parser.add_argument("--vault", required=True, type=Path)
    parser.add_argument("--project", default="lanflow-print-connector")
    args = parser.parse_args()

    repo = args.repo.resolve()
    vault = args.vault.resolve()
    if not repo.is_dir() or not vault.is_dir():
        parser.error("--repo and --vault must be existing directories")

    app_gradle = repo / "app/build.gradle.kts"
    gradle_text = app_gradle.read_text(encoding="utf-8") if app_gradle.is_file() else ""
    kotlin_files = walk_files(repo / "app/src", "*.kt") if (repo / "app/src").is_dir() else []
    project_key = args.project.casefold()
    notes = []
    for path in walk_files(vault, "*.md"):
        text = path.read_text(encoding="utf-8-sig", errors="replace")
        relative = path.relative_to(vault)
        if not relative.parts or relative.parts[0] not in MEMORY_ROOTS:
            continue
        rel = relative.as_posix()
        if not project_key or scalar(text, "project").casefold() == project_key or project_key in rel.casefold():
            notes.append(rel)

    result = {
        "repo": str(repo),
        "vault": str(vault),
        "project": args.project,
        "markers": {name: existing(repo, paths) for name, paths in MARKERS.items()},
        "android": {
            "application_id": gradle_value(gradle_text, "applicationId"),
            "namespace": gradle_value(gradle_text, "namespace"),
            "min_sdk": gradle_value(gradle_text, "minSdk"),
            "target_sdk": gradle_value(gradle_text, "targetSdk"),
            "compile_sdk": gradle_value(gradle_text, "compileSdk"),
            "kotlin_source_files": len([path for path in kotlin_files if "/test/" not in path.as_posix().casefold()]),
            "kotlin_test_files": len([path for path in kotlin_files if "/test/" in path.as_posix().casefold()]),
        },
        "agents_files": sorted(path.relative_to(repo).as_posix() for path in walk_files(repo, "AGENTS.md")),
        "matching_notes": sorted(notes),
    }
    print(json.dumps(result, indent=2, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
