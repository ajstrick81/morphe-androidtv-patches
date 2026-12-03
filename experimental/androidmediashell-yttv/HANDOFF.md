# HANDOFF — androidmediashell-yttv toolkit

State on 2026-11-30: validated standalone build (V1.1) on one device — see `PROOF-2026-11-30.log`
and `TESTING.md`. Nothing upstream-facing is wired into the Manager pipeline; this directory is
self-contained RE/DIY material.

## What is solid

- The injection chain (registry hook → handler loop → Java-wrapper `evaluateJavaScript`) is
  stable across reboots and multiple build cycles; ad-strip results identical to the in-app
  TvScripts chain, as expected given the payload is byte-identical.
- Failure containment: every injected call site falls through to the receiver's original code;
  the hook arm retries on the next `start()` if init fails.
- Log/noise discipline: state-change-only logging + adaptive cadence (1.5 s → 10 s after
  40 consecutive `hook:OK`).

## Open design questions for maintainers (mirrors the issue discussion)

1. Namespace: class names live under a personal placeholder `com.naddler.*` — rename before any
   productization (suggestion in README).
2. Payload sourcing: `script.js` embeds this repo's `TvScriptsPayload` verbatim + a 2-line
   title-probe tail. If productized, referencing the extension payload (or generating the tail)
   would avoid the fork.
3. Productization shape (if ever wanted): a Kotlin `bytecodePatch` profile for the
   AndroidMediaShell target could replace the hand-written smali with fingerprints + `addInstructions`
   — the seams to fingerprint are `WebContentsRegistry.addWebContents` (one call, one put) and the
   registry's holder field. Native/GEN_JNI work (as in `docs/analysis/youtube-tv`) is not needed
   in the receiver builds — the Java wrapper survives there.

## Known limitations

- Requires the modified APK to be the active receiver build (root + re-sign on LineageOS). Google
  receiver builds with enforced verifier signatures on stock firmware are not covered.
- Only `www.youtube.com/tv` is serviced (guard in the payload); other cast targets are untouched.
- If the receiver is updated OTA, the flash must be redone (md5 check in TESTING.md).
