---
name: codex-project-memory-write-lanflow-print-connector
description: Write and maintain durable project memory for the LanFlow Print Connector Android/Kotlin repository and its dedicated Obsidian vault. Use after verified connector changes or explicit requests to bootstrap, document, update, audit, fix, archive, or supersede the Connector hub, architecture, PrintJobV1 contract, Bluetooth SPP transport, raster rendering, Android permissions, DataStore configuration, hardware-test runbooks, or repository AGENTS.md.
---

# LanFlow Print Connector Memory Write

Write only verified, reusable knowledge for future Connector coding sessions.

## Resolve project locations

Use a user-supplied path when present. Otherwise use:

- Repository: `C:\Users\Do\Documents\lanFlow_Print_Connector`
- Vault: `C:\Users\Do\Documents\lanFlow_Print_Connector_vault`
- Obsidian vault name: `lanFlow_Print_Connector_vault`
- Project slug: `lanflow-print-connector`

Verify both directories before operating. Keep note paths relative to the vault root.

## Load required context

1. Use `$obsidian-cli` once for compact discovery/backlinks when Obsidian is running; fall back to `rg` when unavailable.
2. Use `$obsidian-markdown` for every note edit.
3. Read `references/lanflow-print-connector-vault-map.md` before routing notes.
4. Read `references/note-contract.md` before changing metadata.
5. Read `references/android-connector-checklist.md` when Android, Bluetooth, rendering, contract, permissions, build, or hardware behavior changed.
6. Inspect repository evidence before writing. Run `scripts/scan_project.py` for a compact inventory.

## Use atomic note I/O

Use `scripts/vault_note.py` for every note-body create, write, or append. Do not pass note content in command-line arguments.

Before updating a note:

1. Run `stat` and `read`.
2. Preserve the returned SHA-256.
3. Stream the full UTF-8 replacement through stdin with `--expect-sha256`.
4. Require a JSON receipt with the expected path, nonzero byte count, and saved SHA-256.

Never infer success from blank output. Stop and reread on a checksum conflict.

## Write-back gate

Write durable memory only when at least one is true:

- an architecture or product decision changed;
- `PrintJobV1`, MIME handoff, checksum, validation, or schema changed;
- raster layout, ESC/POS encoding, SPP transport, chunking, or retry behavior changed;
- Android permission, intent, DataStore, lifecycle, or return-route behavior changed;
- a difficult bug was reproduced, fixed, and verified;
- build, hardware verification, deployment, recovery, or troubleshooting steps changed.

Do not store speculation, transient logs, customer/receipt payloads, Bluetooth PINs, credentials, Supabase sessions, or claims that lack repository/test/hardware evidence. Mark incomplete work `draft` and state the missing verification.

## Preserve the architecture boundary

- Chrome Android/Next.js is the sender; this repository is the native Android receiver and Bluetooth Classic SPP transport owner.
- The shared JSON file is a self-contained offline snapshot. The Connector must not fetch the bill before printing.
- All receipt text is application-rendered one-bit raster; native printer code pages are not receipt-body authority.
- Preferences DataStore stores device-local non-secret configuration only.
- RFCOMM writes are serialized and chunked.
- Print outcomes are local and ephemeral; do not invent a print-status API, callback, or outbox.
- Repository code, tests, JSON Schema, and hardware evidence describe current behavior. Accepted ADRs describe intent. If they disagree, record the drift instead of silently merging them.

## Route notes

- Update `40_Brain/LanFlow Print Connector Core Brain.md` as the canonical session-start hub.
- Store durable atomic notes in `50_Wiki/LanFlow Print Connector/`.
- Keep the active delivery dashboard at `20_Projects/LanFlow Print Connector.md`.
- Use `30_Areas/Print Operations.md` for ongoing device/fleet responsibility.
- Do not write to `00_Inbox/` or `10_Daily/` unless the user explicitly requests it.
- Update repository `AGENTS.md` only when mandatory context, source navigation, non-negotiables, or verification commands change.

Prefer updating an existing note whose identity is unchanged. For a reversed decision, mark the old note `superseded`, link both directions with a reason, and create/update the successor.

## Verify writes

Run:

```powershell
python scripts/audit_vault.py --vault "C:\Users\Do\Documents\lanFlow_Print_Connector_vault" --project lanflow-print-connector --repo "C:\Users\Do\Documents\lanFlow_Print_Connector" --json
```

Resolve missing metadata, broken/ambiguous wikilinks, isolated durable notes, source-path drift, and conflicting approved decisions against repository evidence.

