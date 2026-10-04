# RR-19 CLEAN WINDOWS PROFILE ACCEPTANCE

Campaign completed under desktop-83a93qh\halerptest on 2026-10-04. Result: PASS for this human-assisted clean-profile, current-user install/use/uninstall campaign. All prior codexsandboxoffline HKCU evidence is excluded.

## Final classifications

| Classification | Result |
| --- | --- |
| RR19_CLEAN_WINDOWS_PROFILE_ACCEPTANCE | PASS |
| RR19_CURRENT_USER_INSTALL_ACCEPTANCE | PASS |
| RR19_SUPPORT_EXPORT | PASS |
| RR19_BACKEND_RECOVERY | PASS |
| RR19_UPGRADE_ROLLBACK_ACCEPTANCE | NOT_VERIFIED |
| INSTALLATION_SCOPE_INCIDENT | SAFE_REPRODUCTION_ENVIRONMENT_REQUIRED |
| PRODUCTION_RELEASE_GATE | NOT_READY |

No per-machine or cross-scope acceptance is claimed.

## 1. PRE-INSTALL BASELINE

Fresh baseline was captured under desktop-83a93qh\halerptest, SID S-1-5-21-3054582943-2076682310-3980611201-1005. USERPROFILE = C:\Users\HALERPTest; APPDATA and LOCALAPPDATA resolve within that profile. The execution token was not elevated. Identity was checked again during recovery.

The specified Local\Programs\HAL ERP, Roaming\HAL ERP and Local\HAL ERP directories were absent. A fresh pre-install top-level APPDATA/LOCALAPPDATA scan for HAL ERP names returned no matches; this includes the subsequently identified package data directory Roaming\hal-erp-desktop. The exact package-name absence observation was added to baseline.json after discovering that name, with its command-transcript evidence basis recorded.

HKCU product and uninstall keys for df4fb062-256a-56e9-b93b-8afa7dcf697f were absent. Fresh read-only inspection found matching native/WOW6432Node HKLM product/uninstall keys absent, no matching machine uninstall registrations, and no HAL ERP directories in either Program Files tree. The baseline measurements replaced the earlier wrong-account evidence.

Evidence: baseline.json; fresh command transcript.

## 2. BACKEND CONNECTIVITY

HALERPTest user-level HALERP_API_BASE_URL = http://127.0.0.1:18089. Machine-level and original shell values were unset. The installed desktop subsequently confirms that exact backend target. Initial health, readiness and liveness requests returned HTTP 200 / UP.

Evidence: backend-connectivity.json; diagnostics-first-launch-ui.json; support-clean-profile.json.

## 3. INSTALLER IDENTITY

Certified installer: C:\Users\Public\HALERP-RR19\HAL ERP Setup 0.1.0.exe.

Measured SHA-256 exactly matches 593dbc93a130e7c453629a34d87148469bf1c37ef15845d89bd1cfa9e49b8a3d.

## 4. CURRENT-USER INSTALL

Ran the normal assisted installer. Explicitly selected Sadece benim için (HALERPTest), meaning Only for me, and verified radio-button checked state = 1. Before selecting Install, verified destination C:\Users\HALERPTest\AppData\Local\Programs\HAL ERP.

Installer reached its completion page. Current-user product/uninstall registrations and Desktop/Start Menu shortcuts point to that installed path. Uninstall registration explicitly uses /currentuser. No administrator elevation was requested or accepted, and no UAC prompt or consent process was observed. Relevant HAL ERP HKLM keys and Program Files paths remained absent. No machine-wide uninstaller was invoked.

Evidence: installer-launch.json; installer-scope.json; installer-directory.json; installed-identity.json; installed-shortcuts.json.

## 5. PACKAGED APPLICATION IDENTITY

Installed executable: C:\Users\HALERPTest\AppData\Local\Programs\HAL ERP\HAL ERP.exe. File version 0.1.0; product version 0.1.0.0.

Installed app.asar SHA-256 exactly matches 42e9afe852488976a066294b95ab2bd4c6b25ea5a748eb37601154f92f7b940a.

User manually ran the installed executable in Electron Node mode to collect process.versions. The resulting runtime JSON was parsed and verified: Electron 44.4.0, Node 24.21.0, Undici 7.29.1. This runtime evidence supersedes earlier static-only version observations.

Evidence: installed-identity.json; runtime-versions.json; runtime-validation.json; runtime-binary-strings.json.

## 6. FIRST LAUNCH

User confirmed the installed login screen under HALERPTest. Observed application processes belonged to DESKTOP-83A93QH\HALERPTest and executed the installed per-user binary. Their data path was C:\Users\HALERPTest\AppData\Roaming\hal-erp-desktop. Initial organization-code, username and password fields were empty; no inherited ASUS login or remembered identity was displayed.

The initial blank-organization-code attempt failed once. After the user supplied RR19-CLEAN-PROFILE, login as RR19.OPERATOR succeeded. Profile menu verified RR19 Synthetic Organization and RR19-CLEAN · RR19 Synthetic Branch. Passwords, signing secrets and JWTs were not written to evidence files.

Evidence: first-launch.json; login-check.json; organization-branch-ui.json.

## 7. DIAGNOSTICS

Installed desktop diagnostics verified desktop 0.1.0, backend 0.1.0, backend target http://127.0.0.1:18089, platform win32, environment prod, database UP, Flyway schema 59, Java 21.0.12, organization ID 6e0d184c-a8b6-420a-aa73-24bc0afeb011 and RR19-CLEAN · RR19 Synthetic Branch.

UTC server timestamp at first check: 2026-10-04T07:26:40.947776900Z. After backend recovery: 2026-10-04T07:52:24.271698400Z.

Evidence: diagnostics-first-launch-ui.json; diagnostics-after-restart-ui.json; diagnostics-after-recovery-ui.json.

## 8. SUPPORT EXPORT

Native Save dialog automation was unstable, so the user completed the native export. The actual save path was C:\Users\HALERPTest\AppData\Local\Programs\HAL ERP\HAL-ERP-support-2026-10-04T07-27-06-957Z.json. That exact file was parsed, verified and copied byte-for-byte to C:\Users\HALERPTest\RR19-CleanProfile-Evidence\support-clean-profile.json. Matching source/destination hashes are recorded.

JSON has only expected runtime/diagnostic fields. Checks verified the expected organization/branch and absence of password, secret, token, authorization, cookie, credential and connection-string fields, the supplied password, the username, and bearer/JWT patterns. No unexpected schema fields were found. The evidence copy survives uninstall; the native copy disappeared with the installation directory.

Evidence: support-clean-profile.json; support-validation.json.

## 9. WRITE / READ

Created exactly one customer through the installed desktop: RR19 Clean Profile Customer. Saved detail and fresh refreshed list verified MUS-000002. Existing RR19 Synthetic Customer / MUS-000001 remained present. Returning through browser history to the submitted form triggered an unsaved-changes prompt; that duplicate form was discarded without a second write.

Representative producer read verified RR19 Synthetic Producer / URE-000001. Product reads loaded the existing 281-entry catalogue, including local catalogue entries such as TBL-P001-V001. No HKS/provider action was invoked.

Evidence: customer-created-ui.json; customer-reread-ui.json; producer-read-ui.json; product-read-ui.json.

## 10. DESKTOP RESTART

Requested normal CloseMainWindow shutdown and verified zero remaining installed application processes. User relaunched from the HALERPTest shortcut. Fresh synthetic login succeeded; diagnostics and customer MUS-000002 remained available.

Evidence: desktop-restart-close.json; desktop-restart-exit.json; diagnostics-after-restart-ui.json; customer-after-restart-ui.json.

## 11. BACKEND OUTAGE / RECOVERY

User manually stopped ONLY backend PID 19264 under ASUS. Independent read-only checks verified PID absent, no 18089 listener, health unreachable, and the same seven PostgreSQL process IDs still running. One manual diagnostics refresh displayed Sunucuya ulaşılamıyor and the desktop remained open.

No retry storm was observed over approximately 55 seconds. The application process set stayed stable, CPU growth was recorded, and TCP snapshots showed no backend connections. Inspection of the installed packaged renderer shows one fetch per apiRequest with no retry loop and no automatic diagnostics retry timer. Limitation: no packet-level count of failed connection attempts was collected.

User then restarted the same certified backend against the unchanged rr19_clean_profile database, reporting successful Hibernate validation, Flyway V59, preserved fixtures, disabled provider transports and a replacement synthetic JWT signing secret. These backend configuration/certification details are user-attested. Independent checks verified java.exe PID 28568 owned loopback port 18089 and health/readiness returned HTTP 200 / UP.

Desktop showed the expected expired-session message after secret replacement. Fresh synthetic login succeeded. Diagnostics reconnected with the same organization/branch, prod, DB UP, Flyway 59, Java 21.0.12 and backend 0.1.0. Fresh customer reread verified MUS-000002, and producer/product reads succeeded again. No ASUS process was stopped or restarted by the agent.

Evidence: pre-outage-processes.json; backend-outage.json; diagnostics-outage-ui.json; outage-observation-start.json; outage-observation-end.json; diagnostics-retry-inspection.txt; backend-recovery-connectivity.json; recovery-session-expiry.json; diagnostics-after-recovery-ui.json; customer-after-recovery-ui.json; producer-after-recovery-ui.json; product-after-recovery-ui.json.

## 12. NORMAL SHUTDOWN

Closed normally with CloseMainWindow and verified no HAL ERP process remained owned by HALERPTest. No force termination was used.

Evidence: normal-shutdown-request.json; normal-shutdown-exit.json.

## 13. CURRENT-USER UNINSTALL

Recorded fresh current-user product/uninstall registration before uninstall. Verified exact UninstallString points to the HALERPTest installed Uninstall HAL ERP.exe with /currentuser. Ran that registered executable with /currentuser through its normal assisted wizard.

The temporary assisted-uninstaller process belonged to HALERPTest and its command line retained /currentuser and the HALERPTest installation path. Wizard reported successful removal and was closed with Finish. No elevation or machine-wide uninstaller was used.

Evidence: pre-uninstall-registration.json; uninstaller-launch.json; uninstaller-assisted-process.json; uninstaller-completion-ui.json.

## 14. POST-UNINSTALL RESIDUE

PASS: installed executable, ASAR and complete installation directory removed; HKCU product and uninstall GUID keys removed; no matching current-user HAL ERP uninstall registration remains; Desktop and Start Menu shortcuts removed; no extra matching shortcuts or HALERPTest application processes remain.

Retained path: C:\Users\HALERPTest\AppData\Roaming\hal-erp-desktop. It contains Chromium caches, storage, preferences and local state. Classification: INTENTIONAL_USER_DATA_RETENTION. This package-specific application data was preserved. No unexpected installer residue was found in the checked installation/registration/shortcut locations.

Matching HAL ERP HKLM keys, uninstall-name scans and both Program Files paths remain absent, matching the fresh baseline. This verifies inspected machine-wide HAL ERP state preservation; it is not a whole-system registry audit or acceptance of another user's installation.

Evidence: userdata-before-uninstall-inventory.json; post-uninstall-residue.json.

## 15. EVIDENCE AND SAFETY BOUNDARY

Authoritative final files are RR19_CLEAN_PROFILE_ACCEPTANCE.md and summary.json in C:\Users\HALERPTest\RR19-CleanProfile-Evidence. Supporting JSON/control snapshots and inspection scripts are in the same directory; evidence-manifest.json records supporting file hashes.

Automatic approval review rejected both automation-enabled and normal application launch commands with blocked by policy, without a further stated reason. User manually completed launch/relaunch and runtime collection. Native support saving and ASUS backend lifecycle actions were also human-assisted. Required verification continued from those actions.

Only the certified installed package was inspected; no repository source or dependency was changed. No external database, provider action, live-data operation, commit or push was performed by the agent. Backend/database/provider configuration assertions supplied by the user are identified above. No per-machine or cross-scope acceptance is claimed. Production release remains NOT_READY and upgrade/rollback remains NOT_VERIFIED.
