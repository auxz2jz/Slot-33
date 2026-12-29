# Printer Lab — Android
Local-network companion for Flashforge Adventurer 3 / 3 Pro, v0.2.0 candidate. Prior v0.1.0 manual connection, fixed read-only queries and camera were verified on physical hardware. This candidate adds structured telemetry, idle-only foreground monitoring, improved discovery and guided testing. No motion, heating, firmware updates or cloud telemetry. See docs/CODEX_HANDOFF.md for tasks, verification and recovery.

## Test on a phone
1. Join the same Wi-Fi as the printer. Install the APK over v0.1.0 (same signing certificate); saved IP should remain. Close FlashPrint and keep the printer idle.
2. Tap Connect / refresh. Confirm all five fixed queries and release succeeded. Check actual/target temperatures against the touchscreen, particularly the bed. Discovery is optional; if no response, use the IP from Tools > About.
3. Tap Start live telemetry and acknowledge the test prompt. Wait for at least two complete refreshes (5 seconds between sessions). It stops if no longer READY, an error occurs, or the app backgrounds. Press Stop to end.
4. Start camera. If idle, select Camera > Manual Mode on the printer. Camera and monitoring can run together; camera stops on background.
5. Start the guided compatibility test, use Run current step, confirm each result or enter a failure note. Export diagnostics after your final guided result; the JSON includes refresh counts, timestamps, command responses and frame evidence. Share only if you choose.
6. Raw replies can be expanded in Diagnostics. No web app: the browser cannot directly use the legacy TCP console.

## Build/test
Build with Android SDK 35 and build-tools; Java 8 bytecode via javac or ECJ, d8, aapt2, zipalign, apksigner. Use build.sh with ANDROID_JAR, BUILD_TOOLS, KEYSTORE and KEYSTORE_PASSWORD, optionally ECJ_JAR. Keep the signing key private and reuse it for updates. Host tests: compile Protocol.java, Telemetry.java and tests/*.java with a Java 8 compatible compiler, then run com.edgar.printerlab.ProtocolTest and com.edgar.printerlab.TelemetryTest.
Mandatory project instructions: https://github.com/auxz2jz/master-instruction-library/blob/main/INSTRUCTION_INDEX.md
