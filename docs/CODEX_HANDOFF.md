# Handoff
Version 0.1.0 — initial candidate; no user-verified app baseline. Printer's camera stream was user-confirmed in browser; stock network console is untested.
## Tasks
- PL-01: implement strictly read-only native Android LAN client. Inputs: stock Adventurer 3 protocol, Android SDK 35. Output: connection/discovery, read-only queries, MJPEG, persistent diagnostics, guided tests. Verify protocol with local mock, compile/sign APK. No heater/motion/firmware commands. Medium reasoning; checkpoint before hardware-changing work.
- PL-02: publish source to empty Slot-33, provide APK, request real-device guided test/export. Verify repo commit, APK signature, library save. Medium reasoning.
- PL-03: user test and inspect diagnostics; no firmware or motion work until confirmed. Medium reasoning, escalate only for protocol ambiguity.
Current phase: initial planning/implementation. No personal device identifiers or private registration codes in repository/logs. Source protocol: https://vegardw.github.io/flashforge-adventurer-3/docs/protocols.html and manufacturer camera manual.

## Candidate verification
- PL-01 implemented: native UI, persisted target, UDP discovery (manual IP fallback), fixed queries, MJPEG frame decoding, bounded rotating JSON trace/crash logging, timeout handling, persistent guided test, redacted export.
- Mock TCP test passed: command framing, privacy redaction, acknowledgement parsing and control release. Android APK compiled and signature verified (v2/v3). Initial ECJ compile failed because Android SDK bootclasspath lacked LambdaMetafactory; fixed using core-lambda-stubs.jar. No emulator/physical device testing in this environment.
- PL-02 source candidate and APK delivery in progress; no verified baseline.
- PL-03 next: install on actual phone, enter local printer IP, run probes and camera, export guided diagnostics. Medium reasoning; no firmware or hardware changes. Quota visibility unavailable. Checkpoint before altering anything that controls motors or heaters.
- Diagnostic coverage: discover validates packet length and source address; probe tracks connection, session, each fixed command and acknowledgement; camera success requires decoded JPEG; stalled connection/frames time out; export completes on output stream close; guided test persists results/notes and correlates events. Camera pauses on background. Discovery may fail on routers that filter multicast; manual IP works independently. Single JSON report excludes images and known identifiers. Export again after completing guided test to include its final result.

PL-02 complete: source commit 4fc41101b00a77be0ea6b1927e595ef6e7cf0c09 published to Slot-33 main; candidate APK delivered privately to user. APK filename Printer-Lab-v0.1.0.apk, SHA256 a173da444161271f2942029ec77de663cd719894893981180ab443243072f5ce, 29166 bytes. Signing certificate SHA256 ae2fe263aa33e5ee3c2b757dc3b2d6deb8d00137d3845a9334851235345578b6. Private candidate-signing backup retained separately in user's saved files, never GitHub. Next PL-03: physical test on Android, diagnostics export. Candidate only.
