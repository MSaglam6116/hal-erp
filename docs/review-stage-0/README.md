# HAL ERP Stage 0 — complete repository inventory

Snapshot: local `develop`, commit `4c356e43d14e35093554b36e650d165703e24445`. Initial tracked working tree: clean. No fetch or remote comparison. Inventory date: 2026-09-28.

Stage 0 is complete. **No implementation is marked reviewed. Stage 1 has not started and requires approval.**

## Deliverables

- [Backend modules, layers and every Java file](BACKEND.md); [all declarations including nested types](java-declarations.csv).
- [Desktop files, symbols, navigation and routes](FRONTEND.md); [routes](routes.csv); [sidebar mapping](navigation.csv); [secondary navigation targets](navigation-targets.csv).
- [Every controller endpoint and frontend mapping](ENDPOINTS.md); [reverse mapping](frontend-api-calls.csv); [API caller references](api-callers.csv).
- [All migrations](MIGRATIONS.md), including V52 `einvoice_izibiz_phase_1` and V53 `einvoice_sale_routing_phase_2`.
- [Multi-page/module workflows](WORKFLOWS.md); [later-verification candidates](CANDIDATES.md).
- [Coverage checklist](coverage-checklist.csv); [every tracked repository path](repository-files.csv).
- [Small ordered review batches](REVIEW_BATCHES.md); [exact file assignments](review-batches.csv).
- [Consolidated machine-readable inventory](inventory.json).

## Exact counts

| Inventory group | Count |
| --- | --- |
| Tracked snapshot files | 1665 |
| Production Java files | 822 |
| Java declarations including nested | 907 |
| Java class declarations | 408 |
| Java record declarations | 299 |
| Java enum declarations | 86 |
| Java interface declarations | 114 |
| Desktop production source files | 206 |
| Desktop Electron runtime files | 2 |
| Desktop component / context files | 68 |
| Desktop API client files | 18 |
| Desktop types files | 18 |
| Desktop page files | 65 |
| Desktop shared utility / configuration files | 29 |
| Desktop hook files | 5 |
| Desktop style files | 1 |
| Route registrations including shell/redirects | 106 |
| Sidebar navigation entries | 27 |
| Controllers exposing endpoints | 57 |
| Controller method/path endpoints | 311 |
| Endpoints with static desktop match | 253 |
| Endpoints without static desktop match | 58 |
| Frontend request occurrences including variable image request | 249 |
| Flyway migrations | 53 |
| Other backend runtime resources | 5 |
| Coverage checklist files including delivery/configuration | 1107 |
| Detailed-reviewed files | 0 |
| Proposed review batches | 241 |

Repository-wide reconciliation (mutually exclusive groups):

| Group | Files |
| --- | --- |
| repository configuration / asset | 15 |
| historical verification artifact | 307 |
| auxiliary executable / build tooling | 2 |
| backend production Java | 822 |
| backend runtime resource | 5 |
| Flyway migration | 53 |
| test source / fixture (not executed) | 206 |
| desktop production source | 206 |
| documentation / reference | 45 |
| operations / data tooling | 4 |

Backend module/layer counts are in BACKEND.md; desktop feature counts in FRONTEND.md. Every batch has an exact count in REVIEW_BATCHES.md. File roles are mutually exclusive; pages may also contain hooks, components, types or API calls. The symbols column retains named function/export declarations, including hooks inside pages.

## Scope and evidence limits

Every tracked path is enumerated, covering production source, runtime resources, migrations, operational scripts and delivery/configuration. Tests, historical artifacts and reference documents are separately enumerated, not executed or counted as production source. Ignored generated/dependency/build/runtime material is outside this tracked source baseline. The untracked-file check found only this report directory. Environment/configuration paths are listed without reading their values.

Source text was scanned for declarations, mappings, imports and request/navigation literals. Selected wiring was inspected to resolve dynamic report/party paths and embedded pages. This is structural inventory, not semantic review. All checklist states remain NOT_REVIEWED. Migration SQL correctness is unassessed. Source line numbers are snapshot-specific.

Endpoint counts cover application controllers, not framework-provided endpoints or external provider operations. Query parameters/path-variable names are normalized. Dynamic report/party requests are expanded from source wiring; product image fetching follows a server-provided URL. Matches do not verify payloads, authorization, transactions, UI execution or provider contracts. Unused/unreachable/duplicate surfaces remain candidates only.

## Changes, commands and unresolved work

Only docs/review-stage-0/ was added: reports, CSV/JSON inventories and three offline inventory scripts. No application code or migrations changed. No architectural change: existing layers/modules are classified, with configuration annotations taking precedence over package placement.

Commands/tools: git status --short --branch; git rev-parse HEAD; git ls-files including untracked enumeration; rg --files and targeted rg -n searches; type for AGENTS.md and selected source; attempted Get-Location; node --version and local TypeScript availability probe; dir for that dependency path; Python report-only inventory scripts; apply_patch for report files. Initial PowerShell launch was blocked by OS policy, so cmd.exe was used. Some exploratory commands had a guessed missing filename or quoting error; corrected scans supplied the inventory. No dependency was installed.

No Maven/npm tests, application startup, database access, external calls, migrations, commits, merges or pushes occurred. Inventory-level candidates and semantic/runtime integrity questions remain deferred. Stage 0 does not certify functionality.
