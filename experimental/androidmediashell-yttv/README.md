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
| `smali/ajstrick81/morphe/receiver/yttv/TvShim.smali` | Hook core: idempotent `start(WebContents)`; arms a `Handler(mainLooper)` loop (1.5 s, relaxing to 10 s after 40 consecutive `hook:OK` responses — adaptive cadence keeps ~40 CPU wakes/h instead of ~2400). |
| `smali/ajstrick81/morphe/receiver/yttv/TvShim$Task.smali` | The loop body: pulls the live WebContents list from the registry (`wcsVivos()`), skips destroyed contents, evaluates the payload, re-schedules itself. |
| `smali/ajstrick81/morphe/receiver/yttv/TvShim$Cb.smali` | `evaluateJavaScript` callback: state-change-only logging (`Log.d`, deduped by last-seen text = ~0 lines steady-state) + keeps the `hook:OK` streak. |
| `smali/WebContentsRegistry.addWebContents.patched.smali` | The one-line registry hook: log the session, call `TvShim.start(webContents)`; **on any exception the handler falls through to the original `HashMap.put`** — the receiver keeps working even if the hook dies. |
| `smali/WebContentsRegistry.wcsVivos.smali` | Helper added *inside* `WebContentsRegistry` (same package) returning the list of live, non-destroyed WebContents — avoids cross-package access to the private session map. |
| `script.js` | Readable copy of the payload: `TvScriptsPayload` (GPLv3; this repo's `extensions/…/TvScriptsPayload.java`) plus two receiver-only additions, a `console.log('AMSShim: …')` in `report()` and a tail probe that returns `hook:OK` to the `evaluateJavaScript` callback. **The build does not read this file**: the copy that runs is the `sSCRIPT` string in `TvShim$Task.smali`. The two are identical; keep them that way. |
| `build/build-receiver-apk.sh` | Full pipeline: `baksmali` the original `classes3.dex`, apply the smali above, `smali assemble`, stage a new APK **preserving each entry's original compression**, re-sign with `uber-apk-signer`. |
| `TESTING.md` | What to flash, what logcat lines to expect, how to measure the cadence, and the rollback path. |
| `LESSONS.md` | Eight field lessons from porting this (smali verifier traps, staging, lifecycle). |
| `PROOF-2026-11-30.log` | Trimmed run log: hook install, session registration, adaptive cadence measurement. |

Run `build/build-receiver-apk.sh` **from this directory** (`experimental/androidmediashell-yttv/`):
it copies `smali/…` by relative path and writes its output to `out/` (ignored by git, so the
baksmali'd receiver tree in `out/work/` can't be committed by accident). The signed APK lands in
`out/signed/`.

## End-user limitations (honest scope)

- **DIY by construction:** root + `/product` remount + re-signing + adb. There is no Manager
  flow for this route; it is not usable on locked-bootloader stock firmware or Fire TV.
- **Client-fetched ads only:** the payload strips what arrives in InnerTube JSON responses
  (ad schedule, sponsored feed items). Server-stitched SSAI / broadcast-style live bumpers are
  outside the reach of a JS boundary hook.
- **Injected after load, not at document start:** the loop evaluates the payload every 1.5 s
  once a session registers, so InnerTube responses parsed before the first eval on a fresh cast
  are not stripped, so the first feed or player response of a session can slip through. (Not
  observed in the 2026-11-30 testing, but nothing prevents it.)
- **Version pinning:** the hook is validated against one receiver build (`3.72.503698`); a
  receiver OTA update means re-flashing (rollback + md5 verification in `TESTING.md`).
- **Server-side drift:** InnerTube protocol/key changes can degrade the strip silently — the
  title-probe (`hook:OK`, `ads: removed N…`) makes degradation observable, but it is
  maintenance-by-observation, same as the other targets here.

If this is ever productized for Manager users (receiver fingerprints or otherwise), all of the
above still applies — it changes the delivery route, not the physics of client-side ad stripping.

## License

GPLv3 (same as the repo). The payload is this repo's `TvScriptsPayload` JavaScript, reproduced
verbatim plus the two-line title probe; the smali is new code written for the receiver target and
carries the same GPLv3. The original, unpatched receiver APK is kept for rollback.
