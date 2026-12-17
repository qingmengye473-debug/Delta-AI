# Delta AI V0.2.12 — verification refresh (2026-12-16)

## Scope
Re-verified the latest persisted `DeltaAI_V0.2.12_build_entrypoint_hardening.zip`. No application source or version changes were made in this run.

## Source-level checks
The aggregate `tools/verify_all.sh` run exceeded this execution environment's 120-second command limit while compiling/running the OCR stub test. That OCR test was then run separately and passed. All remaining checks were run separately and passed:

- Price comparison smoke tests: 8 checks.
- Price-memory CSV exporter: 5 checks.
- Market text parser: 5 checks.
- Trading scan session: 25 checks.
- Market OCR engine stub: recognizer-to-preview callback passed (stub API; not real ML Kit/device OCR).
- Settings catalog: 27 modules, dependency IDs resolved, 35% default, global stop path.
- Price-memory schema: 6 checks.
- Price-memory wiring: 14 checks.
- Market OCR wiring: 12 checks.
- Trading scan UI wiring: 10 checks.
- Price-memory export wiring: 5 checks.
- CSV SAF wiring: 8 checks.
- Capture lifecycle source checks: all listed assertions passed.
- Device profile: 9 checks.
- Release metadata: 4 checks.
- CI contract: 9 checks.

These are source-level tests/static checks, not an Android Gradle build or physical-device test.

## Android build gate
Executed `./tools/build_debug_apk.sh`. It exited with code 2 before Gradle because the runner has OpenJDK 21 while the project's build profile explicitly requires JDK 17. This runner also has no Gradle executable and no configured Android SDK (`ANDROID_HOME` / `ANDROID_SDK_ROOT`). `assembleDebug` was not run; no APK was produced.

## GitHub
The connected GitHub account returned no accessible repositories. No repository could be selected, and no workflow was dispatched. The user must make the project repository accessible to the connected GitHub integration or provide a repository URL before remote CI can be run.

## Device assumptions
The known target baseline remains Snapdragon 7s Gen 2 / arm64-v8a and HyperOS family. 4G/5G SKU, RAM, and exact HyperOS build remain unknown and are not inferred.

## Next gate
Run CI in a reachable GitHub repository using the existing workflow, then inspect the actual workflow run and APK artifact. After that, install on the target phone and validate MediaProjection lifecycle, OCR, thermal/performance behavior, and permissions.
