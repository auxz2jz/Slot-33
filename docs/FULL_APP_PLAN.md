# Printer Lab full-app acceptance candidate (v0.4.0)
Baseline: user-verified partial v0.3.23 X/Y/Z, native G28 failed. v0.3.24 (72eaf65919c2d8466c4511e311a24f6b80a93554) is untested and preserved. User explicitly requests a complete application candidate before grouped physical testing. Never promote it to verified without actual tests.

- PL-46A: pure typed policy/protocol for job viewing, supervised job actions, framed upload, thermal/fan observation; preserve original motion gates. Host fixtures + fake TCP server. High reasoning, exact profile and safe no-retry gates. 
- PL-46B: local file library/import/export, manual upload/start, local filament/accessory maintenance records and estimator. Android UI functional and retained state; test privacy and storage. Medium.
- PL-46C: navigable application dashboard, existing movement/camera, dedicated thermal, job/file, workshop and testing pages; guided grouped test and persistent results, diagnostic coverage map/exports. Medium.
- PL-46D: compile and run all host suites, verify signer, publish source, save APK. Medium; no untested hardware assertions. 
- New hardware paths candidate only. No arbitrary G-code console, unknown motor release, unsafe hotend/fan bypass, factory settings/firmware manipulation, formatting/deleting printer files, or automatic printing. Manual touchscreen instructions for filament, calibration and unsupported accessories. Do not disable safety to meet a feature list.
Progress: baseline checkpoint saved. Next PL-46A.

PL-46A targeted policy test passed (format, heater/print/no-job guards, packet CRC and expected ACK). PL-46B/C initial Android build and signature passed; added full acceptance UI, persisted hold, active-state monitoring, local files, thermal tests, workshop, and embedded preview. Next: final TCP simulator and regression run, privacy/state gates review, checkpoint package and source. Candidate, no hardware verification.

## Diagnostic and physical acceptance coverage
| Group | Evidence collected | Required operator verdict |
|---|---|---|
| 1 Connection/dashboard | probe completeness, identity, negotiated session, state, XYZ/temp/endstop | touchscreen matches |
| 2 Live/background | poll state, stale flags, lifecycle, telemetry and loss | display refresh, rotation/background |
| 3 Camera | frame/save status, errors (not image bytes) | correct live printer and saved picture |
| 4 Light | typed command, ack, LED flag/readback | see ON and OFF |
| 5 Home and moves | paired samples, raw/mapped coordinates, endstops, preflight, outcomes, hold | actual bounded axis motion |
| 6 Assisted return | switch-verified reference, step and endstop result | observe each return step |
| 7 Local print file | format, size, preview result, import/export/library action (no filenames) | file matches |
| 8 Transfer | M28 response, each packet ACK/CRC evidence, M29/finalization, uncertainty hold | inspect stored file name/size/preview on touchscreen |
| 9 Cold sensors | baseline actuals, independently measured room, physical match | confirm both sensors |
| 10 Heater | typed targets, readback, warm qualification, cooldown/off, holds | verify actual heating/cooling on screen |
| 11 Fan | command, ACK and operator observation | physical fan on/off |
| 12 Print job | start file match (redacted), job state/progress, pause/resume/cancel response and outcome | real supervised small test print |
| 13 Workshop | accessory, material/spool, estimator inputs, maintenance records | re-open and verify persistence |
| 14 Export | event counts, raw/sanitized telemetry, app audit, test outcomes | verify JSON saved |

PL-46A–C complete in source. All 17 host regression suites passed, including new mock TCP transfer, job control, malformed ACK refusal, privacy and GX thumbnail checks. Final Android build signed and verified (same signer; version code 28). APK saved. Physical and Android runtime acceptance pending.

PL-47 follow-up (v0.4.1): persist 41 individual test instructions/verdicts with tagged event context and independent sample checkpoints. Retain saved Home through ordinary local moves, normal jogs, continuous background telemetry and brief interruptions. Invalidate on identity change, suspected repeat contradiction/reset, unresolved motion, explicit disconnect or >60s monitoring gap, and print job. Report actual position uncertainty. Keep prior command/motion bounds and safeguards. 19 host suites passed, Android build signing passed; next PL-48 physical test via wizard and diagnostic review.
