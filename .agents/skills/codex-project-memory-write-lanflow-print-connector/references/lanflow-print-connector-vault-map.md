# LanFlow Print Connector vault map

## Identity

- Vault name: `lanFlow_Print_Connector_vault`
- Vault root: `C:\Users\Do\Documents\lanFlow_Print_Connector_vault`
- Project slug: `lanflow-print-connector`
- Repository: `C:\Users\Do\Documents\lanFlow_Print_Connector`
- Sender repository/ADR evidence: `C:\Users\Do\Documents\webapp_to_vercel_2\webapp`

Repository evidence outranks vault notes for current behavior. Accepted ADRs outrank implementation guesses for intended boundaries.

## Canonical routing

| Path | Purpose | Status lifecycle |
| --- | --- | --- |
| `20_Projects/LanFlow Print Connector.md` | Active delivery dashboard and open verification gates | `planned`, `active`, `blocked`, `completed`, `archived` |
| `30_Areas/Print Operations.md` | Ongoing paired-device, field-test, and printer operations responsibility | `active`, `maintained`, `archived` |
| `40_Brain/LanFlow Print Connector Core Brain.md` | Canonical session-start map and non-negotiables | `seed`, `growing`, `evergreen` |
| `50_Wiki/LanFlow Print Connector/` | Atomic architecture, contract, test, bug, and runbook notes | `draft`, `approved`, `resolved`, `superseded`, `archived` |
| `90_System/Skills/codex-project-memory/` | Project-specific reusable references and scripts | System material; excluded from project-note lifecycle |

Do not create another Connector hub. Do not write automatically to `00_Inbox/` or `10_Daily/`.

## Required session context

1. `40_Brain/LanFlow Print Connector Core Brain.md`
2. Relevant notes in `50_Wiki/LanFlow Print Connector/`
3. Repository `AGENTS.md`
4. Repository code/schema/tests for the component being changed

