---
name: codex-project-memory-lanflow-print-connector
description: Load, inspect, compare, or route LanFlow Print Connector project memory. Use when starting or resuming work on the Android/Kotlin Connector, reading its dedicated Obsidian vault, checking architecture or PrintJobV1 context against repository evidence, auditing memory without edits, or deciding whether durable memory should be written. Route edits to $codex-project-memory-write-lanflow-print-connector.
---

# LanFlow Print Connector Memory

Use this entry point for read-only context and intent routing.

## Default locations

- Repository: `C:\Users\Do\Documents\lanFlow_Print_Connector`
- Vault: `C:\Users\Do\Documents\lanFlow_Print_Connector_vault`
- Project slug: `lanflow-print-connector`

Honor user-supplied full paths when present.

## Read-only workflow

1. Read repository `AGENTS.md`.
2. Read `40_Brain/LanFlow Print Connector Core Brain.md`.
3. Load only relevant atomic notes from `50_Wiki/LanFlow Print Connector/`.
4. Inspect repository code, tests, and `contracts/print-job-v1.schema.json` before treating a note as current behavior.
5. Use the sibling writer's `scripts/scan_project.py` or `scripts/audit_vault.py` when a compact inventory or audit is useful.
6. Report drift explicitly. Do not change files in this workflow.

For changes to architecture, PrintJobV1, Android intents/permissions, DataStore, rasterization, ESC/POS, RFCOMM/SPP, hardware calibration, tests, or troubleshooting, read the matching note before implementation.

## Route by intent

- Keep read-only context, comparisons, and audits here.
- Use `$codex-project-memory-write-lanflow-print-connector` for create, update, append, fix, archive, supersede, bootstrap, or `AGENTS.md` work.
- For mixed work, read first, implement and verify, then write only the durable result.

The repository is current-behavior authority. Accepted ADRs are intent authority. Vault notes are navigation and durable memory, never a substitute for verification.

