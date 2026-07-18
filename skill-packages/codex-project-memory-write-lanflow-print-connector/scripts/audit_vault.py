#!/usr/bin/env python3
"""Audit LanFlow Print Connector project-memory notes without changing the vault."""

from __future__ import annotations

import argparse
import json
import re
from collections import defaultdict
from pathlib import Path


LINK_RE = re.compile(r"!?\[\[([^\]|#]+)(?:#[^\]|]+)?(?:\|[^\]]+)?\]\]")
SCALAR_RE = re.compile(r"^([A-Za-z_][\w-]*):\s*(.*?)\s*$")
MEMORY_ROOTS = {"20_Projects", "30_Areas", "40_Brain", "50_Wiki"}
REQUIRED = ("title", "type", "status", "project", "component")
RECOMMENDED = ("tags", "created", "updated")
STATUS_BY_ROOT = {
    "20_Projects": {"planned", "active", "blocked", "completed", "archived"},
    "30_Areas": {"active", "maintained", "archived"},
    "40_Brain": {"seed", "growing", "evergreen"},
    "50_Wiki": {"draft", "approved", "resolved", "superseded", "archived"},
}
ALLOWED_TYPES = {
    "project-hub", "area-hub", "architecture-decision", "coding-convention",
    "print-contract", "api-contract", "known-bug", "runbook",
    "testing-strategy", "lesson-learned", "technical-reference",
}
SOURCE_REQUIRED_TYPES = {
    "architecture-decision", "print-contract", "api-contract", "known-bug",
    "runbook", "testing-strategy", "technical-reference",
}
SKIP_DIRS = {".git", ".obsidian", "__pycache__"}


def clean_value(value: str) -> str:
    return value.strip().strip(' "\'')


def frontmatter(text: str) -> dict[str, object]:
    if not text.startswith("---"):
        return {}
    lines = text.splitlines()
    try:
        end = lines.index("---", 1)
    except ValueError:
        return {}
    data: dict[str, object] = {}
    active_list = ""
    for line in lines[1:end]:
        match = SCALAR_RE.match(line)
        if match:
            key, raw_value = match.groups()
            cleaned = clean_value(raw_value)
            if cleaned:
                data[key] = cleaned
                active_list = ""
            else:
                data[key] = []
                active_list = key
        elif active_list and line.startswith(("  - ", "- ")):
            item = clean_value(line.split("- ", 1)[1])
            if item:
                value = data[active_list]
                if isinstance(value, list):
                    value.append(item)
        elif line.strip():
            active_list = ""
    return data


def values(meta: dict[str, object], key: str) -> list[str]:
    item = meta.get(key, "")
    if isinstance(item, list):
        return [value for value in item if isinstance(value, str) and value]
    return [item] if isinstance(item, str) and item else []


def value(meta: dict[str, object], key: str) -> str:
    items = values(meta, key)
    return items[0] if items else ""


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--vault", required=True, type=Path)
    parser.add_argument("--project", default="lanflow-print-connector")
    parser.add_argument("--repo", type=Path)
    parser.add_argument("--json", action="store_true")
    args = parser.parse_args()
    vault = args.vault.resolve()
    repo = args.repo.resolve() if args.repo else None
    if not vault.is_dir():
        parser.error("--vault must be an existing directory")
    if repo and not repo.is_dir():
        parser.error("--repo must be an existing directory")

    records = []
    identifiers: dict[str, set[Path]] = defaultdict(set)
    for path in vault.rglob("*.md"):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        rel = path.relative_to(vault)
        if not rel.parts or rel.parts[0] not in MEMORY_ROOTS:
            continue
        text = path.read_text(encoding="utf-8-sig", errors="replace")
        meta = frontmatter(text)
        links = [match.strip() for match in LINK_RE.findall(text)]
        records.append((rel, meta, links))
        identifiers[path.stem.casefold()].add(rel)
        for identifier in [value(meta, "title"), *values(meta, "aliases")]:
            if identifier:
                identifiers[identifier.casefold()].add(rel)

    project_key = args.project.casefold()
    records = [
        record for record in records
        if not project_key
        or value(record[1], "project").casefold() == project_key
        or project_key in record[0].as_posix().casefold()
    ]

    missing_metadata = []
    metadata_warnings = []
    broken_links = []
    ambiguous_links = []
    source_path_issues = []
    isolated_notes = []
    incoming: dict[Path, int] = defaultdict(int)
    decision_groups: dict[tuple[str, str], list[str]] = defaultdict(list)

    for rel, meta, links in records:
        root = rel.parts[0] if rel.parts else ""
        if root in MEMORY_ROOTS:
            missing = [key for key in REQUIRED if not value(meta, key)]
            if missing:
                missing_metadata.append({"path": rel.as_posix(), "missing": missing})
            recommended = [key for key in RECOMMENDED if not values(meta, key)]
            if recommended:
                metadata_warnings.append({"path": rel.as_posix(), "missing": recommended})
            note_type = value(meta, "type")
            if note_type and note_type not in ALLOWED_TYPES:
                metadata_warnings.append({"path": rel.as_posix(), "unexpected_type": note_type, "allowed": sorted(ALLOWED_TYPES)})
            status = value(meta, "status")
            allowed_statuses = STATUS_BY_ROOT[root]
            if status and status not in allowed_statuses:
                metadata_warnings.append({"path": rel.as_posix(), "unexpected_status": status, "allowed": sorted(allowed_statuses)})
            if note_type in SOURCE_REQUIRED_TYPES and not values(meta, "source_paths"):
                metadata_warnings.append({"path": rel.as_posix(), "missing": ["source_paths"]})
            if repo:
                for source_path in values(meta, "source_paths"):
                    if not (repo / source_path).exists():
                        source_path_issues.append({"path": rel.as_posix(), "source_path": source_path})

        for link in links:
            targets = identifiers.get(Path(link).stem.casefold(), set())
            if not targets:
                broken_links.append({"path": rel.as_posix(), "target": link})
            else:
                if len(targets) > 1:
                    ambiguous_links.append({"path": rel.as_posix(), "target": link, "candidates": sorted(path.as_posix() for path in targets)})
                for target in targets:
                    incoming[target] += 1

        if value(meta, "type") == "architecture-decision" and value(meta, "status") == "approved":
            decision_groups[(value(meta, "project"), value(meta, "component"))].append(rel.as_posix())

    for rel, _, links in records:
        if rel.parts and rel.parts[0] in MEMORY_ROOTS and not links and incoming[rel] == 0:
            isolated_notes.append(rel.as_posix())

    possible_conflicts = [
        {"project": project, "component": component, "notes": paths}
        for (project, component), paths in decision_groups.items()
        if project and component and len(paths) > 1
    ]
    result = {
        "notes_scanned": len(records),
        "missing_metadata": missing_metadata,
        "metadata_warnings": metadata_warnings,
        "broken_links": broken_links,
        "ambiguous_links": ambiguous_links,
        "source_path_issues": source_path_issues,
        "isolated_notes": isolated_notes,
        "possible_decision_conflicts": possible_conflicts,
    }
    if args.json:
        print(json.dumps(result, indent=2, ensure_ascii=False))
    else:
        print(f"Notes scanned: {result['notes_scanned']}")
        for label, items in result.items():
            if label == "notes_scanned":
                continue
            print(f"\n{label.replace('_', ' ').title()} ({len(items)})")
            for item in items:
                print(f"- {item if isinstance(item, str) else json.dumps(item, ensure_ascii=False)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
