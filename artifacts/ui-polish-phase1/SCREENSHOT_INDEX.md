# HAL ERP UI Polish Phase 1 — Screenshot Index

Run ID: `UI-P1-20260914-01`

| No | File | Evidence |
|---:|---|---|
| 001 | `001-login.png` | Real Electron login screen connected to the normally started local backend. No credentials submitted. |
| 002 | `002-dashboard-foundation.png` | Real Electron renderer; controlled in-memory visual data demonstrates grouped navigation, page hierarchy and financial numeral treatment. |
| 003 | `003-customer-list.png` | Real Electron renderer; contextual empty state and authorized existing action. |
| 004 | `004-customer-form.png` | Real Electron renderer; shared page header, readonly field, form controls and button hierarchy. |
| 005 | `005-validation.png` | Real Electron renderer; existing validation rule with the standardized field-error presentation. |
| 006 | `006-unsaved-changes-modal.png` | Real Electron renderer; destructive modal tone, focus treatment and preserved labels. |

Screens 002–006 used an in-memory API response shim solely to render deterministic UI states. It did not call mutation endpoints, change authentication code, or persist data. Historical screenshots under `artifacts/e2e-acceptance/` and `artifacts/e2e-remediation/` were reviewed but not modified.
