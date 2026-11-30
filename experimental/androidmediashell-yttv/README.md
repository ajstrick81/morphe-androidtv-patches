# AndroidMediaShell (LineageOS cast receiver) — receiver-side TvScripts injection

DIY/RE tooling, **not** a shipping Manager patch. It injects the TvScripts payload (the same
`JSON.parse` boundary strip used by the in-app ["Skip ads" chain](../../patches/src/main/kotlin/ajstrick81/morphe/patches/youtubetv/))
into the **cast receiver** — `com.google.android.apps.mediashell` (AndroidMediaShell), the
Leanback/Cobalt shell that renders `www.youtube.com/tv` on Android TV — so *any* device that
casts gets the ad-free leanback web app.

- **No MicroG RE, no patched YouTube client.** The receiver itself is modified and re-signed.
- **Cost / prerequisite:** root + re-signing the receiver APK as a priv-app (LineageOS, `/product`),
  a personal signing key, and `adb` over the network. Verified end-to-end on one device
  (2026-11-30, see `PROOF-2026-11-30.log` and `TESTING.md`).
- **Fork of the injection idea:** where `STOCK_PATCH_FEASIBILITY.md` adds a *caller* inside the
  stock YouTube ATV app (GEN_JNI native `evaluateJavaScript` with a JNI pointer), this toolkit
  instead calls the *Java wrapper* `WebContents#evaluateJavaScript(String, JavaScriptCallback)`
  directly — in the receiver build the wrapper survives R8 (the receiver always has at least one
  caller), so no JNI/pointer work is needed. The choke point is the receiver's own
  `WebContentsRegistry.addWebContents`, through which every cast session (one per receiver
  page, shared by all controlling phones) must pass.

| File | What it is |
|---|---|
| `smali/com/naddler/TvShim.smali` | Hook core: idempotent `start(WebContents)`; arms a `Handler(mainLooper)` loop (1.5 s, relaxing to 10 s after 40 consecutive `hook:OK` responses — adaptive cadence keeps ~40 CPU wakes/h instead of ~2400). |
| `smali/com/naddler/TvShim$Task.smali` | The loop body: pulls the live WebContents list from the registry (`wcsVivos()`), skips destroyed contents, evaluates the payload, re-schedules itself. |
| `smali/com/naddler/TvShim$Cb.smali` | `evaluateJavaScript` callback: state-change-only logging (`Log.d`, deduped by last-seen text = ~0 lines steady-state) + keeps the `hook:OK` streak. |
| `smali/WebContentsRegistry.addWebContents.patched.smali` | The one-line registry hook: log the session, call `TvShim.start(webContents)`; **on any exception the handler falls through to the original `HashMap.put`** — the receiver keeps working even if the hook dies. |
| `smali/WebContentsRegistry.wcsVivos.smali` | Helper added *inside* `WebContentsRegistry` (same package) returning the list of live, non-destroyed WebContents — avoids cross-package access to the private session map. |
| `script.js` | The payload: `TvScriptsPayload` verbatim (GPLv3; this repo's `extensions/…/TvScriptsPayload.java`) + a two-line tail probe that returns `hook:OK` (observable through the patched `titleWasSet`). |
| `build/build-receiver-apk.sh` | Full pipeline: `baksmali` the original `classes3.dex`, apply the smali above, `smali assemble`, stage a new APK **preserving each entry's original compression**, re-sign with `uber-apk-signer`. |
| `TESTING.md` | What to flash, what logcat lines to expect, how to measure the cadence, and the rollback path. |
| `LESSONS.md` | Eight field lessons from porting this (smali verifier traps, staging, lifecycle). |
| `PROOF-2026-11-30.log` | Trimmed run log: hook install, session registration, adaptive cadence measurement. |

> ⚠️ The class namespace `com.naddler.*` is a personal placeholder — rename to taste
> (suggests `ajstrick81/morphe/receiver/yttv/…`) — the receiver dex has no ProGuard map to
> conflict with, but consistency with the repo's namespace is welcome.

## License

GPLv3 (same as the repo). The payload is this repo's `TvScriptsPayload` JavaScript, reproduced
verbatim plus the two-line title probe; the smali is new code written for the receiver target and
carries the same GPLv3. The original, unpatched receiver APK is kept for rollback.
