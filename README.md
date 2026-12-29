# Printer Lab — Android
Local-network diagnostic companion for Flashforge Adventurer 3 / 3 Pro. Version 0.1.0 candidate. No machine movement, heater changes, firmware updates, cloud or external telemetry. Generic IP placeholder; enter the address shown on your printer.
See docs/CODEX_HANDOFF.md for task queue, testing and recovery. Mandatory global rules: https://github.com/auxz2jz/master-instruction-library/blob/main/INSTRUCTION_INDEX.md

## Test on a phone
1. Join the same Wi-Fi as the printer and install the candidate APK.
2. Get IP from Tools > About; enter it (IPv4). Discovery is optional.
3. Run read-only tests when printer is idle and FlashPrint is disconnected. The app acquires and releases a standard control session, sending M115/M105/M114/M119/M27 only.
4. Start camera. If idle, select Camera > Manual Mode on printer.
5. Run Test this version and export the final diagnostic JSON. Share only if you choose.
6. No web app: browsers cannot directly speak the raw TCP 8899 console. Android was selected for direct local access.

Build with Android SDK 35 and build-tools; Java 8 bytecode via javac or ECJ, d8, aapt2, zipalign, apksigner. Use build.sh with ANDROID_JAR, BUILD_TOOLS, KEYSTORE and KEYSTORE_PASSWORD, optionally ECJ_JAR. Keep the signing key private and reuse it for updates.
