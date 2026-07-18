# LanFlow Print Connector note contract

Use YAML lists instead of comma-separated values.

```yaml
---
title: Connector SPP Transport
type: architecture-decision
status: approved
project: lanflow-print-connector
component: bluetooth-spp
stack:
  - android
  - kotlin
  - bluetooth-classic
created: 2026-07-15
updated: 2026-07-15
tags:
  - project/lanflow-print-connector
  - printing
source_paths:
  - app/src/main/java/com/lanflow/printconnector/SppPrinterTransport.kt
related:
  - "[[Printing Contract]]"
---
```

## Types

- `project-hub`
- `area-hub`
- `architecture-decision`
- `coding-convention`
- `print-contract`
- `api-contract`
- `known-bug`
- `runbook`
- `testing-strategy`
- `lesson-learned`
- `technical-reference`

## Status by path

- `20_Projects/`: `planned`, `active`, `blocked`, `completed`, `archived`
- `30_Areas/`: `active`, `maintained`, `archived`
- `40_Brain/`: `seed`, `growing`, `evergreen`
- `50_Wiki/`: `draft`, `approved`, `resolved`, `superseded`, `archived`

For durable notes, require `title`, `type`, `status`, `project`, `component`, `tags`, `created`, and `updated`. Add `source_paths` whenever a note states current repository behavior. Use repo-relative paths. Put external ADR/manual paths in an evidence section rather than `source_paths`.

## Evidence and linking

- Separate implemented behavior, accepted intent, and pending hardware verification.
- Use one note per stable decision, contract, bug, test strategy, or runbook.
- Add a short explanation after every relationship wikilink.
- Mark replaced decisions `superseded` and link to their successor.
- Never store raw print jobs, customer data, credentials, Bluetooth PINs, or transient logs.

