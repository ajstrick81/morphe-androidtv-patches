Netflix (Android TV) Ad & Playback System Design — A Reverse-Engineering Analysis
=================================================================================

> A reconstruction of how the Netflix Android TV app (`com.netflix.ninja`, `13.0.1 build 25028`, armeabi-v7a) delivers and schedules advertisements, and where that pipeline can be cut. It is derived from **on-device observation** on a retail **Onn 4K (Google TV, armeabi-v7a)**: static analysis of `libnetflix.so`, an in-process capture of the decrypted manifest from the JS-engine heap, `logcat` from the app's own runtime, and network captures across real ad breaks.
>
> Every claim below is grounded in something we watched on the device: a captured `ads:[…]` array, a `KILLMARK` self-stamp, a host footprint, a version string in the binary.
>
> This is a companion to the working ad-suppression patch in [morphe-androidtv-patches](https://github.com/ajstrick81/morphe-androidtv-patches) and a sibling to the [Prime Video](https://github.com/ajstrick81/morphe-androidtv-patches/blob/main/docs/PRIME_VIDEO_ATV_SYSTEM_DESIGN.md) and [Pluto TV](https://github.com/ajstrick81/morphe-androidtv-patches/blob/main/docs/PLUTO_TV_ATV_SYSTEM_DESIGN.md) teardowns. It documents *why* the patch works, and the several confident wrong turns that came first.

> **Scope and credit.** This is an **Android TV** teardown: a native monolith (`libnetflix.so`), an in-process JS engine, and an on-device byte-patch delivered through a cloned app. It is **not** the Netflix *web* app. The canonical web-architecture teardown is **sshh12's** [Netflix System Design, reverse-engineered from live network traffic](https://gist.github.com/sshh12/dda3a89514f850c459380b18b1f7eb7b) (Akira, Cadmium, Shakti, Pinot, MSL, FTL, Ichnaea…), and this analysis builds on that naming and the MSL model. Where the two overlap (MSL, the manifest, Pinot pages) we reuse sshh12's terms; the ATV-specific mechanism and the patch are our own.

> **Applies to** `com.netflix.ninja` `13.0.1 build 25028`, patches **v1.37.4**. Netflix's ad logic is **downloaded JavaScript**, re-minified server-side without an app update, so exact byte anchors drift (see §9); the shipped strip carries rename-tolerant fallbacks for exactly that reason.

---

## 0. TL;DR — the one-paragraph version

Netflix on Android TV is a thin Java shell over one large native library, `libnetflix.so` (~84 MB, soname `libandroid_netflix.so`), which embeds a JavaScript engine, a renderer (**Gibbon**), a static OpenSSL, and Netflix's **MSL** (Message Security Layer) in JS. The player, the manifest handling, and **all ad-break logic** are downloaded JavaScript (the *appboot* and player bundles), fetched at runtime and **RSA/ECDSA signature-verified** at rest. Ads are **pure same-host SSAI**: served from the same Open Connect hosts as the content, with no separate ad domain to block, and the ad schedule arrives inside the **decrypted manifest** as an `adverts.adBreaks[…]` / `ads:[…]` structure. That decryption happens *inside* the app, so the plaintext ad data and the ad-break code both live in the JS engine's heap at runtime — downstream of MSL and of the signature. The signature is a verify-on-**load** gate; it says nothing about the bundle once it is executing. So the strip runs **in-process**: a bundled frida-gadget (inside a cloned Netflix that passes both anti-tamper checks) applies one length-preserving edit, before playback, to the `getAdMetadata` ad-break builder so it returns an empty list — the same empty-break shape Netflix's own servers return most of the time, which the client already knows how to play cleanly.

---

## 1. Architecture Overview

```mermaid
flowchart TB
  subgraph device["Android TV device (Onn 4K / Google TV, armeabi-v7a)"]
    dex["Java shell (dex)<br/>NetflixApplication / NetflixService<br/>thin: no ad logic, no JS bridge class"]
    subgraph so["libnetflix.so (~84 MB, soname libandroid_netflix.so)"]
      js["JS engine (V8 13.2.152.45)<br/>runs appboot + player bundles"]
      gibbon["Gibbon renderer<br/>loadScript / eval"]
      ssl["static OpenSSL 3.2.1"]
      msl["MSL (Message Security Layer, in JS)<br/>decrypts the manifest"]
    end
    dex -->|nativeGibbonStartup| so
  end
  occ["appboot + player bundles<br/>appboot.netflix.com / occ.*.nflxso.net<br/>downloaded JS, signature-verified"]
  oca["Open Connect (OCA)<br/>oca.nflxvideo.net<br/>content AND ads — same host (SSAI)"]
  gibbon -->|loadScript → eval| occ
  msl -->|MSL request/response| oca
```

| Role | Host |
|---|---|
| Appboot / player JS bundles | `appboot.netflix.com`, `occ.a.nflxso.net/genc/nrdp/…` |
| API / manifest (MSL) | `nrdp-cell*.prod.ftl.netflix.com` |
| Content **and ads** (SSAI) | `oca.nflxvideo.net` (Open Connect) — same hosts |
| Telemetry (only non-Netflix host seen) | `sessions.bugsnag.com` |

Two facts shape everything:

1. **The player is downloaded JavaScript, not compiled into the APK.** The dex is a thin shell; every `advert*` string in it is Bluetooth-LE casting or the Google advertising-ID, not video ads (proven by decompiling the BLE agent). The ad-break logic lives only in the bundles Gibbon loads at runtime via `loadScript → eval`.
2. **Ads are same-host SSAI.** A real pre-roll session touched 18 hosts; the only non-Netflix one was `sessions.bugsnag.com` (crash telemetry). The ad came from the same `oca.nflxvideo.net` Open Connect hosts as the content. **There is no ad host to block and no ad-free tier to unlock** — DNS filtering cannot help.

> **A note on the engine.** Early markers in the binary (`HERMESATOM`) suggested Hermes. The later, more rigorous **load-hook ABI decode** (issue #168, §10) proved the JS engine on this build is **V8 `13.2.152.45`** (32-bit, no pointer compression), by decoding its `FunctionCallbackInfo` ABI and reading V8 `String` objects live on device. The shipped strip does not depend on which engine it is — it scans process memory for plaintext JS *source* and edits it — but the load-hook does, so the engine identity mattered enough to pin down.

---

## 2. The at-rest walls (and why none of them is the wall)

Netflix protects the pipeline in three independent layers, all real:

```
TLS (Cronet / static OpenSSL)  →  MSL (Message Security Layer, in JS)  →  appboot RSA/ECDSA signature
```

- **TLS** is statically linked, so there is no system trust store to lean on for a network MITM.
- **MSL** encrypts the API/manifest exchange in JS, so the manifest is ciphertext on the wire.
- The **appboot bundle** (the player + ad JS) is **signature-verified** against a public key baked into `libnetflix.so` (`appboot_key` / SPKI / RSASSA), so a modified bundle at rest is rejected.

Each is a **verify-on-load / on-the-wire** gate. None of them survives execution:

- MSL must **decrypt** the manifest to play it, so the plaintext ad-break data exists as a JS-heap object at runtime.
- The signature check runs **once**, before execution; afterwards the player JS — including the ad-break builder **and its own empty-break branch** — is plaintext in the engine's heap.

We never modify the signed bytes at rest. The strip operates on the **runtime heap**, downstream of every at-rest check — exactly the Prime Video lesson (at-rest integrity is irrelevant once the plaintext is executing).

> **This was originally called unbeatable.** The first assessment concluded "not strippable" — correct about the network (nothing to block) and the at-rest layers, wrong about the conclusion, because it read a **load-time door** as a **runtime wall**. The tell was in its own data: **~6 of 7 titles played with no ad.** The same signed appboot ran its own graceful no-ad path most of the time. A "no-ads" path the client executes several times an hour, with the retail signature intact, is not hypothetical — it is the seam.

---

## 3. Getting a patchable process: the clone and two anti-tampers

On a retail TV, Netflix is a **preinstalled, Netflix-signed system app** that can't be replaced or uninstalled without root. So the patch installs as a **package-rename clone** (`com.netflix.ninja.clone`) that runs alongside stock. Renaming the package tripped two separate anti-tamper checks, both of which had to be defeated for the clone to run at all:

1. **DexGuard CertCheck (Java).** An obfuscated `Runnable.run()` reads the APK signing certificate and deliberately crashes when it isn't Netflix's (`CertCheck failed, crash!!!`). The **Disable Netflix CertCheck** patch prepends `return-void` to that method, anchored on the unique crash string so it survives DexGuard's name rotation.
2. **`RJni_SignatureCheck` (native).** `libnetflix.so` hardcodes `getPackageManager().getPackageInfo("com.netflix.ninja", GET_SIGNATURES)`. Under the renamed clone that is a cross-package query, which Android 11+ package visibility blocks → it returns null → `GetObjectClass(null)` → `SIGABRT` in `nativeGibbonStartup`. The fix is not a hook: the **Clone Netflix** patch injects `<queries><package android:name="com.netflix.ninja"/></queries>`, restoring visibility so the query returns **stock Netflix's genuine signature** and the native check passes.

This is why **stock Netflix must stay installed**: the clone's native anti-tamper reads the stock app's real signature. Log into the clone; leave stock installed and idle.

Getting this far — a renamed clone that boots past both tamper checks with the appboot JS live in the heap — is what turned "not strippable" back into a tractable problem.

---

## 4. The broken oracle (why early results were noise)

Netflix's server **does not serve an ad on every ad break.** Unpatched, ~2 of 3 titles play the pre-roll *marker* but no ad (empty fill). So "3 of 4 titles were clean!" at n=3–4 measured the server's own random fill, not the patch. Judging by whether an ad visibly played is meaningless here.

The reliable oracle is the **data**, captured read-only from the decrypted manifest in the heap during a confirmed ad:

```jsonc
// Real ad served (populated)
"adverts":{"adBreaks":[{"ads":[{"timedAdEvents":[{"event":"adProgress",...}], ...},{...}], ...}]}

// Server's own no-ad path (empty) — returned ~2/3 of the time
"adverts":{"adBreaks":[{"ads":[], "actionAdBreakEvents":{"start":{...},"stop":{...}}, ...}]}
```

`"ads":[{…}]` = a real ad; `"ads":[]` = no ad. Binary, readable in-process, independent of the screen. The shipped monitor turns this into two counters: `rawRealPods` (populated `ads":[{` still in memory) and `KILLMARK` (`__adkill`, stamped when the strip empties a populated break). `KILLMARK` rising with `rawRealPods` present is proof of a real kill; `KILLMARK=0` with `rawRealPods>0` is the drift alarm (§9).

---

[![Netflix ATV ad strip: the encrypted manifest is decrypted in-process by MSL, ad code and data become plaintext in the V8 heap, and libgadget/killads.js empties getAdMetadata to the server's own no-ad shape](https://raw.githubusercontent.com/ajstrick81/morphe-androidtv-patches/main/docs/diagrams/netflix-ad-path.png)](https://ajstrick81.github.io/morphe-androidtv-patches/diagrams/netflix-ad-path.html)

> ▶ **[Explore the interactive diagram](https://ajstrick81.github.io/morphe-androidtv-patches/diagrams/netflix-ad-path.html)**. Step through four guided views: *Why in-heap*, *The kill*, *Clone + tamper* and *Drift + fallback*. Also in the repo as [`docs/diagrams/netflix-ad-path.html`](https://github.com/ajstrick81/morphe-androidtv-patches/blob/main/docs/diagrams/netflix-ad-path.html), a single self-contained file that works offline.

## 5. The removal seam — empty the ad breaks the way the server already does

### 5.1 What does *not* work (each fails a specific way)

- **Lie to the server** — `supportsAdBreakHydration=false`, `dropAdBreak=true`, `hasAds=false`. The playgraph expects the breaks it was told about → `tvq-pb-101` (server refuses playback).
- **Empty the reactive model** — force `MediaEventsAdBreaksModel.getAdBreaks()` → `[]`. That model only *records* breaks for the UI as they occur; the pre-roll still played. Wrong seam.
- **Re-patch in a loop** — a 4 s `setInterval` that rewrites JS source mid-load **corrupts the app** (intermittent `tvq-pb-101`). Rule, learned the hard way: apply **once, pre-playback**; never hammer live memory.
- **Native MSL-text transform** — rewriting the decrypted JSON at the OpenSSL boundary only covers the *compressed* pre-roll path; mid-roll **hydration** responses arrive uncompressed and would be missed. The JS object layer is the only convergence point for both.

### 5.2 What works: `getAdMetadata` → empty list (MASTER)

On 13.0.1 all ad breaks flow through one builder in the player JS:

```js
a.prototype.getAdMetadata = function (a) {
  var b, c, d = this.mediaEventsManager.getAds(a);
  if (d) { var e = …; b = d.map(function (a) { return new r.StatefulAdBreak(a, …) }) }
  else return;
  b = this.adBreakHydrator.enrichAds(b);
  b = this.adErrorHandler.enrichAds(a, b);
  b = this.enrichAdsWithEmbeddedExtension(a, …);
  return … b …
};
```

Two length-preserving edits, applied together and atomically:

- **M1:** `if(d)` → `if(e)` — skip building real `StatefulAdBreak`s. `e` is the variable declared just inside the branch (`if(d){var e=…`), so it exists but is still empty at the condition; the script checks that from the source first (it was `if(0)` until v1.73.2, see below).
- **M2:** `else return;` → `else b=[];` — `b` becomes a **valid empty array**, so every downstream `enrichAds()` is a `map` over `[]` and returns `[]`.

The result is the server's own empty-break shape, so the client runs its designed no-ad path (`emptyAdBreakComplete` → content plays), with no structural lie and no `tvq-pb-101`.

> **Why both edits, atomically.** An earlier build flipped only M1 (`if(d)`→`if(0)`), which hit `else return;` and returned **undefined** for ad titles while `getAds()` still returned real ads → state inconsistency → crash on Back/teardown. The rule: locate **both** sites before writing **either**; if only one is found, write nothing (the builder stays intact = crash-safe) and dump the region to re-anchor. Never return `undefined`; always a valid `[]`.

> **Why never a constant condition** ([#376](https://github.com/ajstrick81/morphe-androidtv-patches/issues/376)). V8 drops code behind `if(0)`, together with the inner functions in it. It also throws away the bytecode of functions that haven't run for a while and recompiles them from source. If `getAdMetadata` had already run before the edit landed (a home-screen preview is enough), the recompiled version had fewer inner functions than the function object remembered, and V8 aborted the process: `Check failed: closure_feedback_cell_array()->length() == feedback_metadata()->create_closure_slot_count()`. forumaster caught that message on AFTKA on 2026-12-29. `testing/test_killads_v8_recompile.js` reproduces it in real V8 and checks every edit against it. The rule: an edit must not change how many inner functions V8 sees.
>
> The same test shows the other half: code that ran before the edit keeps its ads until V8 recompiles it. That's why a slow TV can still show pre-rolls after `apply DONE` (#414).

### 5.3 Defence in depth — the other hooks

`getAdMetadata` (MASTER) is the primary kill. The script also carries, all one-shot and length-preserving:

| Hook | Target | Effect |
|---|---|---|
| **ADV** | `adverts.adBreaks` normaliser (`ba.map` → `[].map`) | empties ad breaks at their single upstream source |
| **A** | legacy `metadata.ads[]` pod model | covers pre-refactor appboots (no-ops when absent) |
| **A2** | `_syncAdsLength` (`metadata.ads` → `metadata.axs`) | zero `AseAd` objects built, whatever populated the break |
| **DAI** | `applyDaiPrefetch` (`0!==e.size` → `0===e.size`) | returns content unchanged when DAI ads are present |
| **B** | pause overlay (`<x>.displayAd` → `void 0`, any one-letter local, every copy, large regions included; #414), plus **B-PAGE** (fetched pause page → `null`) for the newer route (§6) | no pause-screen ad opportunity |

Opt-in, default-off: **FP/GAID** (blank the reported local IP/MAC/SSID and advertising-ID) and **HH/MHU/CLCS** (suppress the household / "you're traveling" prompt — client-side only; the real detection is server-side and public-IP-driven, so a home-region VPN clears it too). The household seam was identified with reference to **Nikflix** (YidirK, GPL-3.0), credited in `NOTICE`; no code shared.

### 5.4 Delivery

The strip ships as a **frida-gadget in SCRIPT mode**, bundled into the clone's `lib/armeabi-v7a/` alongside the ad-kill script and a config that runs it at load. The gadget runs **inside Netflix's own process at launch** — no PC, no root, no frida server. Two patches, both default ON: **Remove Netflix ads (bundle engine)** (writes the gadget + script + config, flips `extractNativeLibs=true`) and **Remove Netflix ads (loader)** (injects `System.loadLibrary("gadget")`). The signature check ran before load, so operating post-load needs no signature fight.

---

## 6. Pause ads — a separate subsystem

The pause-screen ad (shown when you pause on the ad tier) is **not** a manifest ad break, so the `getAdMetadata` kill doesn't cover it. It is a client-rendered overlay driven by a GraphQL Pinot page (`PinotPlaymodePauseAdPage` vs `PinotPlaymodePauseNoAdPage`, the server's own no-ad variant). Hook **B** forces the display selector's `e.displayAd` to `void 0` so no ad opportunity is presented. This is a genuinely separate seam; a field report (#166) showed a server-pushed pause ad still slipping through on some builds, which is the drift class covered next.

**Second route (2026-12-25, 13.2.3 build 27285, onn 4K Plus).** With hook B in place 19 s after launch, before any pause, a pause ad still showed. The same script holds a newer controller (its screen is `PauseAdDEPPContainer`) that never reads `displayAd`. It fetches `pinotPlaymodePausePageV2` and shows the page when its type is `PinotPlaymodePauseAdPage`. Hook **B-PAGE** makes the fetcher return `page: null`, which takes Netflix's own "invalid page" exit: the ad is cancelled, the normal pause screen stays, and later pauses in that playback skip the request. Netflix's code also logs its own ad-error event on that path. In the next session on the same device and title, three pauses showed no ad and playback resumed after the two that had ended when the log was checked. Parts of this route were already in the August 2026 notes. **It exists on 13.0.1 too:** `PATCH B-PAGE` landed in every launch willster78 reported from a Fire TV Cube on 2026-12-27, and none of the pauses in those sessions showed an ad ([#414](https://github.com/ajstrick81/morphe-androidtv-patches/issues/414)). That makes it the likely cause of his pause ads.

---

## 7. The seams — where the design is patchable

| Hook | Layer | Effect |
|---|---|---|
| **MASTER** (`getAdMetadata` M1+M2) | player JS, in-heap | **the primary kill** — every break → empty list |
| **MASTERw** | player JS | rename-tolerant fallback (§9) |
| **ADV / ADVw** | manifest normaliser | empty `adverts.adBreaks` at source |
| **A / A2** | legacy pod model | cover pre-refactor / leaky legacy titles |
| **DAI** | dynamic ad insertion | don't stitch prefetched DAI ads |
| **B** | pause overlay | no pause-screen ad |
| **FP / GAID** *(opt-in)* | device signal | blank reported IP/MAC/SSID + advertising-ID |
| **HH / MHU / CLCS** *(opt-in)* | household gate | suppress the "you're traveling" prompt (client-side) |

Prerequisites (both default ON, both required for the clone to run): **Clone Netflix** and **Disable Netflix CertCheck** (§3).

---

## 8. Non-obvious findings (the expensive lessons)

1. **Signed ≠ sealed.** The appboot signature rejects a modified bundle *at rest*. After it passes, the ad code and the decrypted ad data are plaintext in the JS heap. Operate there.
2. **The client already ships a no-ad path.** The server empty-fills ~2/3 of breaks, so the app runs `emptyAdBreakComplete` constantly. Producing that exact empty shape beats fighting the ad path — and avoids `tvq-pb-101`, which fires whenever you lie to the server about breaks it scheduled.
3. **"Did an ad play" is a broken oracle.** Measure the data (`ads:[]` vs `ads:[{…}]`) with a self-stamp (`__adkill`) and a raw-pod counter, not the screen.
4. **Target the data chokepoint, not a reactive/display accessor.** `getAdBreaks` (records breaks after the fact) and the pause render gate both failed; `getAdMetadata` (builds every break before consumption) is the real one.
5. **Return a valid empty, never `undefined`.** Half-emptying `getAdMetadata` crashed on teardown. Atomic both-or-neither edits.
6. **Never re-patch live memory in a loop.** One pre-playback edit. A repeated rewrite corrupts the running bundle. (REARM, §9.1, keeps this rule: it writes only where the original bytes are still present, so it edits each fresh copy once and never touches an edited site again.)
7. **Native transport isn't the convergence point.** Mid-roll hydration is uncompressed; only the JS object layer sees both pre-roll and mid-roll.
8. **SSAI has many shapes.** Prime Video buries scheduling in a native engine (patched at the `memcpy` boundary); Pluto exposes it as an un-obfuscated DASH parser (patched at `parse()`); Netflix exposes it as signature-locked downloaded JS (patched in-heap after the signature). The layer where the ad timeline becomes readable decides the whole approach.

---

## 9. Drift: downloaded JS re-minifies without an app update

Because the ad logic is **downloaded** JS, Netflix can re-minify it server-side at any time — no APK update, no version bump — and the exact byte anchors stop matching. That is not hypothetical: on 2026-09-10 the strip silently stopped (issue #166), `KILLMARK=0` while `rawRealPods>0`. The `getAdMetadata` MASTER anchor had drifted (`if(d)`→`if(e)`, a new middle branch, a newline before the enrich chain) and the ADV normaliser with it.

The response was **rename-tolerant fallbacks** (v1.36.0):

- **MASTERw / ADVw** re-anchor by *stable API tokens* (`getAds`, `adBreakHydrator`, the ad-normaliser's distinctive `.map(function(a,b){var ` callback shape) and wildcard the churny single-character locals, so a pure re-minify no longer breaks the kill. Still atomic, still reading the real accumulator variable before writing (never hardcoding `b`).
- A **`<<<DRIFT`** alarm and an **ANCHOR MAP** self-report make the next drift obvious at a glance.

On-device (#166), MASTERw re-anchored and killed the pre-roll with no crash and no DRIFT. Two smaller items surfaced in the same report — an ADVw over-match (benign; MASTER does the kill) and a pause-ad slipping through — and were folded into the hardening. This is the normal cost of a downloaded-JS target, and the reason the strip is built to degrade to a re-anchor rather than a silent miss.

### 9.1 Long-lived processes: re-arm after the TV wakes (#370, #369)

The edits land on one **copy** of the ad code, and the script used to stop scanning at `apply DONE`. On Fire TV the clone keeps running while the TV sleeps, so one process can last a day or more. Issue #370 (Fire TV Stick 4K Max, Fire OS 7, v1.62.4) logged pre-rolls in a process whose `V3-ADV`/`V3-MASTER` edits had verified about 23 hours earlier. The process had not restarted (no new `killads ready`), and the ads played right after the TV woke. A freshly started process was ad-free. #254 (onn 4K Plus) described the same pattern: ads the next day, and a force stop fixes them. The leading explanation is that Netflix rebuilds its JavaScript inside the process when it resumes, so the live ad code is a fresh, unpatched copy. The logs are consistent with that but do not show the rebuild itself. On 2026-12-04 an onn 4K Plus (13.2.1-27207 clone) showed the same thing after about 41 hours in one process, and a force stop removed the ads at once (#369; that process's launch log had rolled over).

**REARM** in `killads.js` closes that gap:

- **Triggers.** A 5 s watchdog treats a tick that arrives more than 60 s late by the wall clock as a wake: the process was suspended. Every 15 s it also re-reads the bytes written at the last landing (through the kernel reader on Amazon ARM32, so a freed page returns an error instead of faulting). If those bytes have changed, that copy is gone.
- **Foreground check** ([#414](https://github.com/ajstrick81/morphe-androidtv-patches/issues/414)). The wake trigger needs the process to be suspended, and a Fire TV Cube stays awake in standby (always-listening mic), so it never sees a gap. Every 5 s the watchdog also reads `/proc/self/cpuset` (`/proc/self/oom_score_adj` as a fallback) to see whether Netflix is the top app. When Netflix is back on top after 10+ minutes away, it runs one read-only check for unpatched ad code, the same check the periodic one uses (about 5 s on a Cube), and opens a window only on a hit. A full window there would scan for minutes as playback starts, the moment the #376 aborts came on Amazon ARM32. It logs `FG trigger armed (cpuset)`, `FG: Netflix left the top`, `FG: Netflix back on top after …`, then `FG check ok: …` or `REARM #n: foreground: unpatched …`.
  - **The pause ad that came back, first seen after a standby** (willster78's Cube, Fire OS 7, 13.0.1; [#414](https://github.com/ajstrick81/morphe-androidtv-patches/issues/414)). The likely cause is the second pause-ad route (§6), blocked since 1.73.0. Three logged nights before that, each with one Netflix process from launch to the end:

    | Night | Standby | What the script saw on the return | Pause ad |
    |---|---|---|---|
    | Dec 21 | 33 min | pause-ad code gone 16 s into standby; a new copy patched 7.1 s after the return | every pause |
    | Dec 22 | 98 min | no rebuild; both patched copies in memory, every check clean | all 3 pauses |
    | Dec 22-23 | 46 min | part of the pre-roll patch gone, no unpatched copy found; both pause-ad copies in place | none in 5 pauses |

    - **An edit that lands after V8 has compiled the code** would explain Dec 21, but not Dec 22, when nothing was rebuilt.
    - **It isn't only standby.** On Dec 26 the same tester saw the pause ad after what he describes as a fresh start (Netflix closed during standby, opened after the wake). There is no log of that session.
    - **A second code path that hook B doesn't match** would explain Dec 22 and Dec 26. One is now known: the pause page that B-PAGE blocks (§6). 13.0.1 has it too: on Dec 27, with B-PAGE in place, three fresh starts and three standbys (21, 29 and 50 min) showed no pause ad. Netflix doesn't show one every time, so this is strong evidence, not proof. A resume after Netflix rebuilt its code during a standby hasn't come up yet. The Dec 22-23 test build couldn't show it, because it listed only `displayAd` sites, and that route never reads `displayAd`.
    - **The load-hook (§10) is not a known fix.** A probe on `nrdp.gibbon.eval` saw no script loaded around either of the last two returns.
- **Missing pause route** (#414). Hooks B and B-PAGE (§6) have a flag each. They shared one in 1.73.0, so whichever landed first ended the search for the other. Page code that loaded after `PATCH B` then waited for the first periodic check, about 5 min after launch, and that hit opened a full window which kept scanning for the other families for 30 minutes. Now, when only one route has landed, a read-only scan looks for the other 10, 20, 40, 60, 90, 120, 180 and 240 s later, and only at 30 and 90 s on Amazon ARM32 (#376). A hit is patched in place, with no window. After that the foreground and periodic checks keep looking, and so does one scan at the end of each window. **During a window** the fixed looks go on, and the window looks once for the missing route when it patches a rebuilt copy of the other one, because both sit in the same script. 1.73.1 did neither, a regression from 1.73.0: on willster78's Cube (Dec 27), Netflix rebuilt the script 23 s after launch, B-PAGE was patched again at t+27.6 s, and B stayed unpatched beside it until the window closed at t+1876 s. The one pause he reported from that time showed no ad. It logs `pause retry: B-PAGE not found yet, looking again ...`, then `PATCH B-PAGE: ...` or `pause retry: no B-PAGE code found; ...`. `apply DONE` and `ANCHOR MAP` show `B` and `B-PAGE` separately. The looks during a window are host-tested only.
- **Periodic check** (from #369). Every 5 minutes (15 on Amazon ARM32, where each scan goes through the slower kernel copy; the first at +5 min), a read-only scan looks for an unpatched copy of each family that has landed (V3-ADV, V3-M2, B, B-PAGE, and the exact ADV/M1/A2 anchors). An edited site no longer matches its own anchor, so a hit is fresh code. A hit opens a window like the other triggers. This covers a rebuild while the TV is awake that leaves the patched copy in memory. Periodic re-arms are at least 10 minutes apart and capped at 12 per process; at the cap only this check stops. The scan's own run time is not counted as a wake gap. It logs `REARM check ok: ...` on its first run and then about every 30 minutes.
- **Saved compiled copies** (#317, #414, 2026-12-31). Netflix saves compiled copies of its scripts: once when a script loads, and again shortly after the UI is up, by which time the copy can include functions that have already run. A host test on V8 12.4 (Netflix ships 13.2) showed that an edit to the source text is ignored for a function restored from such a copy. On a Philips/TPV TV with builds installed over each other, ads kept playing although every edit was verified; after `pm clear`, three launches of the same build and the same episode had none. `pm clear` wipes more than these copies, so this fits the explanation but doesn't prove it. `killads.js` now changes the bootstrap JS (in `libgibbon.so` on 13.2.x, inside `libnetflix.so` on 13.0.1) before it runs: the later save is switched off on every launch, and the first launch after an install or update also clears the saved copies, which keeps the sign-in. Household builds still clear on every launch. Look for `PATCH GIBBON` in the log. First test of the clearing on that TV (commit 15afc82, 13.0.1, installed over a build that had just shown an ad): signed in throughout, and no ads on launches 1 and 3. On launch 1 the clearing may have come too late: the launch scans had started after 8 s and kept the script busy while the engine loaded. They now wait for the engine. Launch 2 had a mid-roll: there the edit landed only at t+127.8 s, so the ad code had probably run before it. That is the slow-scan problem the V3 retries address. The first-launch marker also failed on that TV, so all three launches cleared; it now uses the engine library's folder.
- **Further copies after launch** (#370, Dec 10 initial log, Fire TV on the build without the periodic check). V3 patched copy 1 at t+32 s. Netflix dropped it about 20 s later, and the 15 s check opened REARM #1, which patched the replacement copy within 0.5 s (t+52 s). `apply DONE` came at t+61 s, and after that nothing scanned until the periodic check at +5 min. The first title still opened with a pre-roll at about t+2.4 min. The likeliest explanation is a further copy that Netflix built after the launch passes had stopped, possibly when playback started (the household module is known to be re-evaluated on play). The log itself doesn't show that copy. Two changes follow from it:
  - **Follow-up sweep.** For 10 minutes after the kill first lands, and again after every REARM window, a read-only check runs every 15 s. It looks for an unpatched copy of the V3 ad code and, on a hit, patches every unpatched copy in place. The copies already patched are left as they are, so no flags are cleared and no window opens. It logs `V3 follow-up: checking ...` when it starts and `V3 follow-up: done (n checks, m further copies patched)` when it ends. **It is off on Amazon ARM32** ([#376](https://github.com/ajstrick81/morphe-androidtv-patches/issues/376)): there each check copies memory through the kernel reader (about 2 GB per window on a 4K Max), and the AFTKA aborts all came inside that window, about 5 s after playback started. With it off, forumaster's A/B on the same stick had no aborts and no pre-rolls in 5 plays. **The link to scanning is weaker than it looked, though.** On 2026-12-27 that stick aborted on v1.73.0 with the follow-up off, about 11 minutes after the last scan and 4.2 s after a DRM session opened. Ten later Home-and-resume runs on the same stick were clean, even though a REARM window was still rescanning. In the failed resume neither a video decoder nor a key request was logged, although good resumes log both within about half a second, so Netflix seems to have stalled before playback was set up. **Cause found on 2026-12-29:** V8 itself aborts, because of our `if(0)` edit, when it recompiles `getAdMetadata` (section 5.2). That happens when a title or preview starts, which is why it looked tied to DRM sessions and scans. The follow-up stays off until the fix is confirmed on a device. Those devices log `V3 follow-up: off on Amazon ARM32 (#376 ...)` once and keep the wake, sentinel and periodic checks.
  - **Every copy, not just the first.** Once V3 has landed, each launch pass (at most every 10 s) also sweeps for every remaining unpatched copy, and so does the follow-up sweep. It logs `V3: another unpatched copy of the ad code @...` and `V3: copy n patched ...`. A copy counts only when both its ad-break code and its `getAdMetadata` (M2 plus the M1 guard) are present. An incomplete copy (still loading, or a fragment) is left untouched, logged once as `incomplete`, and patched by a later sweep once it is whole. The newest patched copy becomes the main one, and the earlier ones stay on the 15 s check, so every patched copy is watched. A copy that disappears opens a window like any other change. Once that window closes, the copy is dropped from the list (`stopped watching ...`).
- **Window.** A trigger clears the ad flags and re-runs only the patch families that had landed (normally V3 and B). Their search tokens no longer match a copy that was already edited, so every hit is unpatched code. After a landing, the same every-copy sweep runs, because V3 edits only the first hit. If nothing turns up within 3 minutes, the previous state is restored and the window closes. If the window finds some families unpatched but never finds the others (say only a late copy's pause-ad code), those others keep their earlier patched state when it closes (`kept the earlier patch for ...`). Before this, their flags stayed cleared and the main copy went unwatched.
- **Evidence.** Each window logs `REARM #n: <trigger>; patched copy intact x/y; re-checking ...` and ends with either `ad kill re-applied ...` or `no unpatched ad code in 180.0 s; the patched copy is still the live one`. The first outcome confirms the rebuild explanation on a real device. If the second appears and ads still play, the cause is something else.
- **Cost.** At most one window of launch-like scans per trigger. Between triggers it costs a timestamp check every 5 s, a few small reads every 15 s, and the periodic scan (about 5 s every 5 minutes on an onn 4K Plus, measured on #369's build; not yet measured on a Fire TV Stick).
- **Limits.** A copy built after the launch passes stop is caught by the next follow-up check (up to 15 s) within the follow-up windows; on Amazon ARM32, which has no follow-up, only by the periodic check. Outside them, it is caught only by the periodic check. A title started in that gap can still show a pre-roll. A rebuild while the TV is awake is caught only at the next periodic check, so up to 5 minutes of titles (15 on Amazon) can still show ads. A title started in the first seconds after a wake can still beat the re-arm, just as at launch. The load-hook (§10) would remove both limits.

---

## 10. The load-hook — the drift-proof endgame (researched, not yet shipped)

Heap byte-patching wins a race: our scanner must edit the source before the engine compiles and runs it. On a fast start the first title can keep its ads. The drift-proof fix is a **load-hook**: intercept the appboot/player JS **at the `loadScript → eval` boundary, before compilation**, and rewrite the ad-break builder in the source buffer. Then timing and re-minification both stop mattering (re-anchor once per shape, at the one point all source flows through).

Status of that work (issue #168):

- ✅ **Engine ABI solved.** V8 `13.2.152.45`, 32-bit, no pointer compression; the `eval` callback thunk and worker were located, and a V8 one-byte `String` was read live on device (chars at `+12`, length at `+8`).
- ✅ **Large bundles `eval` as plain source** (an ~8 MB appboot body was window-scanned end to end), so the hook can intercept and rewrite them — an earlier "code-cache blocks it" theory was tested and **retracted**.
- ⬜ **Remaining work is device-state, not RE.** Our anchors (`getAdMetadata`, the household module) live in **lazily loaded** modules that only `eval` when playback starts or a household challenge mounts — neither of which we could trigger on a household-gated test unit. Getting past the gate (a home-region VPN or a one-time verify) to catch the player bundle eval'ing is the next step, then the length-preserving source rewrite lands there.

Until then, the in-heap strip (with wildcard fallbacks) is what ships and works.

---

## 11. Practical reference — observe it yourself

* **Prove SSAI:** capture a session during a real ad; the only non-Netflix host is `sessions.bugsnag.com`. The ad arrives from the same `oca.nflxvideo.net` hosts as content. Nothing to block.
* **The data oracle:** read the decrypted manifest from the heap during a confirmed ad; `"ads":[{…}]` = ad, `"ads":[]` = no ad.
* **The shipped strip:** `adb logcat -s KILL` on the clone shows `OBS…: KILLMARK=… rawRealPods=… rawDisplayAd=…`, the `PATCH MASTER…/ADV…/A2/DAI/B` install lines, the `ANCHOR MAP` summary, and `<<<DRIFT` if an anchor stops matching.
* **Confirm the clone is healthy:** it boots past DexGuard CertCheck and `RJni_SignatureCheck` only with stock Netflix installed (it reads stock's genuine signature).

Named systems (Netflix's, per sshh12's web teardown, as they appear on ATV):

```
libnetflix.so (libandroid_netflix.so)  the native monolith
Gibbon           renderer + loadScript/eval          MSL       Message Security Layer (manifest crypto, in JS)
appboot          downloaded player/ad JS (signed)    Pinot     paged UI (incl. pause-ad pages)
getAdMetadata    the ad-break builder (MASTER seam)   adBreakHydrator   builds scheduled breaks pre-playback
adverts.adBreaks the manifest ad-break array          StatefulAdBreak   per-break state (metadata.ads)
OCA              Open Connect (oca.nflxvideo.net) — content AND ads (SSAI)
```

---

## 12. Scope

* **On-demand (pre-roll + mid-roll): removed** in-app, no DNS. The strip empties every ad break to the server's own no-ad shape; the app plays the empty break cleanly.
* **Pause-screen ad: removed** via a separate overlay seam (hook B).
* **Drift: expected and handled.** Downloaded JS re-minifies server-side; the wildcard fallbacks re-anchor, and the load-hook (§10) is the drift-proof endgame once device-state unblocks it.
* **Not a subscription bypass.** A valid, paid, ad-tier account is required; you log in normally. This removes ads and trims telemetry inside an app you already pay for.

---

## 13. References & acknowledgments

* **sshh12** — [Netflix System Design, reverse-engineered from live network traffic](https://gist.github.com/sshh12/dda3a89514f850c459380b18b1f7eb7b). The canonical **web** teardown; the source of the system names (MSL, Pinot, the manifest model) this ATV analysis reuses. Start there for the web architecture.
* **Nikflix** (YidirK, GPL-3.0; API-block contributor Buckibarnes17) — the CLCS interstitial-enforcement seam that informed the household-prompt suppression. Credited in `NOTICE`; no code shared (independent native-app byte-edit implementation).
* Companion teardowns in this repo: [Prime Video](https://github.com/ajstrick81/morphe-androidtv-patches/blob/main/docs/PRIME_VIDEO_ATV_SYSTEM_DESIGN.md) and [Pluto TV](https://github.com/ajstrick81/morphe-androidtv-patches/blob/main/docs/PLUTO_TV_ATV_SYSTEM_DESIGN.md).
* The reporter of issue #166, whose precise on-device oracle logs pinned the server-side re-minify and made the wildcard re-anchor a clean fix.
* Patch + source: `patches/…/netflix/` and `patches/src/main/resources/netflix/native/killads.js`; research in `experimental/netflix-native-adstrip/` and `experimental/netflix-household-loadhook/`.

---

## 14. Closing note

Netflix looked like the one that couldn't be done: TLS you can't MITM, MSL you can't read on the wire, an appboot bundle you can't modify at rest. Every one of those is true, and none of them is the wall — because each is a gate the app itself has to pass through to play anything. The TLS terminates in-process. MSL decrypts in-process. The signed bundle executes in-process. By the time the app knows which ads to play, the ad schedule is plaintext in its own heap, in code that carries a built-in "no ads" branch it already runs most of the time.

The honest part is that this one fights back. It is downloaded JavaScript, re-minified whenever Netflix likes, so the strip has to expect to be broken and re-anchor rather than fail silently — and the truly durable fix (the load-hook) is still ahead of us. But the shape of the answer never changed.

**The lock was only ever on the outside. The app was carrying the key the whole time; it has to, every time it plays.**

---

_Reverse-engineered from on-device observation for the [morphe-androidtv-patches](https://github.com/ajstrick81/morphe-androidtv-patches) project. No Netflix source, keys, or credentials are included. Findings reflect `com.netflix.ninja` `13.0.1 build 25028` as observed through September 2026 (patches v1.37.4); Netflix's downloaded ad JS changes without notice._

_Revision history: **r1** (2026-09-23) first edition — original Android TV teardown; builds on sshh12's web system-design analysis (credited)._
