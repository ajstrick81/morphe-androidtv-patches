---
name: "morphe-patch-authoring"
description: "Use for any Morphe (patcher 2.x) patch work on an Android or Android TV app: writing, fixing or re-targeting a patch; a new app version or broken fingerprint; a new ad seam or new app; a bug report that ads came back or an app crashes, spins or won't install after patching; VerifyError or patch-abort failures; and native ad-kill work (Frida gadget scripts, hook .so libraries)."
license: GPL-3.0
---

# Morphe patch workflow (portable)

A field-tested loop for Morphe patches: **find the seam → fingerprint it on stable
structure → cut at the safest point → verify the effect on a real device → ship.**
It came out of an Android TV ad-removal repo (~20 apps) and is written so it drops
into any Morphe patch project.

Before you start, read the project's own `CLAUDE.md` / contributor docs. Where they
disagree with this skill, **the project wins.** Then fill in (or find) the values in
`## Project profile` at the bottom. Every `<PLACEHOLDER>` in this file refers to it.

## Posture

- A "wall" is a hypothesis about a limit, not a verdict. When something looks sealed
  (native code, "baked-in" SSAI, encryption), dig one level deeper and test the claim
  on a device before accepting it.
- Go for the real mechanism over a shallow workaround, but retract a wrong claim the
  moment evidence says so.
- "Applied" in the patcher log proves a fingerprint resolved. It does not prove the
  hook works. Only device evidence does.

## Step 0: before any patch work

1. **Fetch first.** `git fetch origin` and check what landed on the main branch for this app.
   A local branch can be far behind, and the fix may already have shipped.
2. **If it starts from an issue or user report:** read it for the exact title, episode,
   timestamps, device, region and steps. Reproduce *that* on the device, not a convenient
   stand-in, and capture matching evidence (logcat, manifest) before editing. Reproduce on the
   **stock** app too. After the fix, re-test the same title and report before/after against the
   reporter's own numbers. Check their device's ABI: a 32-bit test device can't reproduce an
   arm64 report.
3. **Use a static index if you have one** (a seam scanner, a smali trigram index such as Google
   `codesearch`) before grepping a whole decompiled tree: big apps have 30k+ smali files. Scan the
   **stock** store build. A scanner's seams are leads, not proof.

## Pick the path

1. **App updated; patch broke or needs a new target** → Path A (drift).
2. **Same app, new surface** (pause ads, live breaks, overlays, a prompt) → Path B from step B2.
3. **New app** → Path B from the top.
4. **Native engine** (a hook `.so`, a Frida gadget script, ad logic in a JS VM) → whichever path
   fits, plus `references/native.md`.

## Path A: version drift

1. Get the **stock** store build of the new version (not a patched one: patched builds
   carry bumped version codes). If it's a split bundle (`.apkm`/`.xapk`), merge it to a
   universal APK first (see Build and test). Decompile with apktool to smali. Never
   commit APKs or decompiled sources.
2. If the project has a drift checker or seam index, run it before touching code.
   Otherwise, for each fingerprint, search the new smali for its anchors (return type +
   params + the stable references / strings it matches).
3. Classify each fingerprint:
   - **Still unique and matching** → usually zero code changes; just add the new target.
   - **Signature, access flags or strings changed** → re-anchor on something stable (see
     Fingerprint rules).
   - **Class gone** (R8 rename) → find it by its `.source` file name, its SDK calls, or
     its sibling methods. The renamed class usually keeps its `.source` attribute.
   - **Matches more than one method** → tighten with a `custom` guard.
4. Diff the hooked method's body against the last good build. If it's
   instruction-identical, say so in the target comment.
5. Native code drifts too, and a Kotlin drift checker can't see it: a pinned address or
   byte pattern silently stops matching. See `references/native.md`.
6. Add the target (Compatibility rules), build, device-test (Build and test), then
   update docs (Finish).

## Path B: new seam or new app

1. **Look for a shipped sibling.** Match the app's package, player and ad SDK against
   apps the project already patches. Apps on the same player or SDK family usually share
   seams (same media3 + IMA stack, same vendor player). A sibling turns a new app into a
   port, so read its fingerprints first.
2. **Classify the engine:** client-side ad SDK (Google IMA / IMA-DAI, FreeWheel, etc.),
   manifest SSAI / SGAI (ads stitched into HLS/DASH), or proprietary native/JS pipeline.
   This decides what is removable from bytecode at all.
3. **Find delivery before code.** Network evidence beats guessing: a DNS filter's query
   log (AdGuard Home / Pi-hole, filtered to the device's IP) and an on-device capture
   (PCAPdroid) show which hosts serve ads and which are load-bearing. Note load-bearing
   hosts before blocking anything (some apps won't start without their ad SDK host).
4. **Map four layers** for the seam:
   delivery (host / manifest element) → code seam (the method the fingerprint matches) →
   patch evidence (the log line your code prints when it acts) → device signature (what
   logcat shows when an ad really plays).
5. **Choose the cut point, in this order** (go down only when the higher one doesn't exist):
   1. **Select the ad-free variant the server already sends** (a fallback stream type,
      a CDN-failover manifest). Removes ads at the source; no timeline repair.
   2. **Empty the ad schedule:** cue points → empty `long[]`, ad-break list → empty
      list, an empty IMA `StreamRequest`. The player never enters a break.
   3. **Mark breaks as already watched** so the app's own skip logic jumps them.
   4. **Mask on screen** (slate + mute) when ads are in the pixels of a live
      server-stitched stream and nothing upstream is reachable. Say so in the description.
6. **Zero the ad *data*, never the flow the player waits on.** Content start is often
   gated on an ad callback (`onAdsManagerLoaded`, ads-loader events). Neutering the
   callback hangs playback on an infinite spinner. If ads are gone but you see a spinner,
   black gap, stutter or a caught SDK NPE, you cut too far downstream: move upstream to
   the schedule.
7. **Region / tier behaviour has many inputs.** If offers depend on region, list every
   input before testing: IP, Play storefront country, account country, device locale,
   and whether the APK is re-signed. Changing any of these is behaviour beyond ad
   removal, so it's a separate opt-in patch.
8. Write the fingerprints and the patch. Logic beyond a one-line hook goes in a Java
   extension, not in long hand-written smali.

## Fingerprint rules

- **Verify targets in smali, never trust jadx names.** jadx invents deobfuscated names
  that don't exist in the bytecode. Use jadx to read, smali to anchor.
- Match **structure and stable references**, not obfuscated names: return type,
  parameter types, access flags, and references to library APIs that R8 can't rename
  (e.g. `Lcom/google/ads/interactivemedia/v3/api/AdsManager;->start()V`).
- `strings` only scopes to the target method's own body, not its siblings. To pin a
  method by something elsewhere in its class, use a `custom = { method, classDef -> ... }`
  guard (e.g. "the class that also has a method returning `AdsRequest`"), or scan
  `method.implementation?.instructions` for the reference you need.
- **Make sure it's unique.** A loose fingerprint that matches the wrong method patches
  silently and breaks something unrelated. Add one more constraint until only one can match.
- Example `custom` guard:

  ```kotlin
  object CuePointsToTimesFingerprint : Fingerprint(
      returnType = "[J",
      parameters = listOf("Ljava/util/List;"),
      accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
      custom = { _, classDef ->
          // Pin to the ad-util class: the one that also builds an IMA AdsRequest.
          classDef.methods.any {
              it.returnType == "Lcom/google/ads/interactivemedia/v3/api/AdsRequest;"
          }
      },
  )
  ```

- Avoid pinning an R8 name (`La/b/c;->d`). If you must, give that patch its own
  `Compatibility` that lists only the build(s) it was verified on, with a comment saying why.
- Comment each fingerprint with: what it hooks, the concrete method on the current build,
  why it's unique, and why patching it is content-safe.

## Patch rules

- **Use `methodOrNull?.`** (nullable accessor) so a future miss degrades gracefully.
  The eager `.method` aborts the *whole patch* on a miss, and `try/catch` around it is
  not reliable because some fingerprints resolve outside `execute {}`. Use `.method`
  only when a miss must be fatal.
- `implementation!!.instructions.clear()` throws `UnsupportedOperationException`.
  To neuter, use Morphe's `returnEarly()` / `returnEarly(false)` / `returnEarly(0)`, which
  emit verifier-correct returns for the declared type, or prepend
  `addInstructions(0, "return-void")`.
- Hand-written smali must be verifier-correct for the return type and fit the method's
  register count. Empty `long[]`:
  `const/4 v0, 0x0` / `new-array v0, v0, [J` / `return-object v0`.
  `VerifyError` with `type=Undefined` / `type=Conflict` usually means a register held the
  wrong type at the return, or you used a register the method doesn't have.
- **Two patches inserting at index 0 of the same method with internal `:labels`** give
  `VerifyError: invalid branch target`: the first block's branch target is frozen and the
  second prepends before it. Use `addInstructionsWithLabels(0, ..., ExternalLabel("x",
  method.getInstruction(0)))`, and device-test with both patches enabled. CI that only
  compiles can't catch this.
- Obfuscated SDK internals (e.g. IMA's `StreamRequest` impl class and VOD/Live type
  constants) differ **per app**. Read them from that app's own bytecode (its
  `createVodStreamRequest`), never copy them from another app.
- The patch `name` is the user-facing identity: renaming it breaks users' saved
  selections. Packages and classes can move freely.
- **Descriptions are honest about scope**: what's removed and what isn't
  ("Live DAI is not affected"). Anything beyond ad removal (clones, household/region
  prompts, origin blocks, TLS/cert trust overrides) is opt-in and states its trade-off.
- **Stay local.** No project-owned servers, analytics or telemetry. Take away tracking,
  don't add it. Only patch apps you're entitled to use, and respect upstream licences
  (Morphe and most patch repos are GPL-3.0).
- **Emit a patch-evidence log line** (local logcat only) saying what the hook decided,
  including when and why it did nothing (`manifest left unchanged: 30 periods, 0 ad
  markers`). Drift then shows up as "evidence quiet, device signature present".
- **Extensions fail open**: if a lookup fails, keep the app's original value and log why.
- Extension entry points called only from injected smali need a ProGuard/R8 `-keep`
  rule, or R8 strips them and the hook dies with `NoClassDefFoundError`.

## Compatibility rules

- Targets live in one place per app (a constants / compatibilities file), **newest first**.
- Match the app's `versionName` **verbatim** (spaces, suffixes and all).
- If the project targets TV, set the form factor explicitly on every `Compatibility`
  (`formFactor = FormFactor.TV`). Left out, it defaults to mobile, and managers can drop
  TV patches when a phone patch source covers the same package.
- A new build is `isExperimental = true` until device-tested. The comment above it
  records: device + ABI, date, what was verified, what was not, and who tested it
  (credit outside testers).
- Remove builds the service has cut off server-side instead of leaving them listed.
- If one patch misbehaves on a build the others support, give that patch its own
  `Compatibility` excluding that build.

## Build and test

0. **Plan before you build.** Finish all edits and verify the core assumption (smali, a
   static index, Ghidra/r2, earlier device logs) first. If it's still unproven, put
   diagnostics in the *same* build. Aim for one build, one install, one verification pass.
1. **Build the bundle** (`./gradlew :patches:build`). Check Gradle's exit code: on
   failure the previous `.mpp` is still in `build/libs/` and the CLI will happily patch
   with the stale bundle and report "Applied". After a release bump the filename changes,
   so always pick the newest `.mpp`, never a hard-coded version.
2. **Merge split bundles** to a universal APK (APKEditor `m -i <bundle> -o <out>`).
   `base.apk` alone has no native libs and crashes silently before logcat. Check the
   `.so` files survived.
3. **Patch with the Morphe CLI**, logging full output to a file (don't pipe through
   grep, so a stall is visible). Look for `Applied: <name>` per patch. Watch for CLI flags
   that are silently ignored. The CLI keeps its tmp and an auto-generated keystore next
   to the jar, so run it from a fast local disk.
4. **Sign with one stable keystore** so rebuilds install in place (`adb install -r`)
   without losing the login. `INSTALL_FAILED_UPDATE_INCOMPATIBLE` = different signer:
   uninstall first, or use a package-rename clone for system apps.
5. **Launch and confirm alive.** TV apps use `LEANBACK_LAUNCHER`:
   `adb shell monkey -p <pkg> -c android.intent.category.LEANBACK_LAUNCHER 1`. Crash scan:
   `FATAL|AndroidRuntime|VerifyError|NoClassDefFound|UnsatisfiedLink`.
6. **A clean crash scan does not mean playback works.** Infinite spinner + no picture
   + no fatal is often the *device*, not the patch (e.g. contiguous graphics memory
   (CMA) exhaustion on low-RAM TV SoCs: `alloc failed ret:-12`, low `CmaFree` in
   `/proc/meminfo`). Check device health before and after playback tests; the fix is a
   reboot, not a rebuild. Install → force-stop → relaunch churn causes it, so results
   after a long reinstall loop without a reboot are not evidence.
7. **Verify the effect on-device** with continuous logcat while playing content:
   content starts promptly, no ad pods, no scrubber markers, no stall at break
   positions, pause behaviour, **and the patch-evidence line appears**.
8. **Test matrix for any ad patch:** one DRM movie, one DRM episode, one non-DRM title,
   and a second non-DRM title from a different show; add live if the app has it. Play or
   seek **past the first mid-roll**: a 30-second test only proves pre-rolls. Never use
   DRM (or its absence) as the only ad-vs-content discriminator; find a marker the ad
   itself carries (an ad `EventStream`, a beacon/tracking element, an ad-CDN path, a
   SCTE/ID3 cue). Tell DRM apart in logcat by decoder name (`...decoder.secure`).

### When something breaks

- **Reproduce on the stock app first**, under the reporter's exact conditions (region,
  account type, device), before blaming any patch.
- **Bisect with a resolve-only no-op build** (every injection reduced to `nop`) before
  bisecting hooks one at a time. If the symptom persists, the patch is a bystander.
- **Check the evidence can exist** before planning to debug by logcat: some players log
  nothing about ad decisions at default verbosity.
- **No ad request to find?** Suspect the manifest. A seekable ad that's always the same
  creative and ramps quality like content is server-stitched. Dump the manifest (a
  temporary debug build is fine); logcat truncates long lines at ~4000 chars.

## Done means

Don't call a patch done, or say "works", until every line holds:

- [ ] Main branch fetched; no duplicate fix.
- [ ] Build exit 0; newest bundle; `Applied: <name>` for every patch in the CLI log.
- [ ] Launches; crash scan clean.
- [ ] Device health checked before and after playback.
- [ ] **Patch-evidence line seen in logcat**, not just "Applied".
- [ ] Played **past the first mid-roll**; seeking across a former break works; pause, resume,
      next episode and live channels (if any) still work.
- [ ] Test matrix covered (DRM movie, DRM episode, two non-DRM titles, live). For a bug
      report: the reporter's exact title.
- [ ] If more than one patch touches a method: tested with all of them enabled.
- [ ] Native change: host test added and passing in CI; both ABIs handled; untested ABIs
      stated.
- [ ] Target comment says what was and wasn't verified; still experimental until confirmed.
- [ ] Docs updated (Finish).

## Finish

1. Update the project's seam/mechanism notes (what the seam is, drift history). If they're
   generated, regenerate rather than hand-editing.
2. Update the README status table / per-app write-up. Archive superseded public posts
   rather than deleting them.
3. Research and failed experiments go in an `experimental/` or `analysis/` folder with
   a README recording what was learned. Failed experiments are knowledge.
4. Ship: short-lived branch → conventional commit → PR into the main branch → wait for
   green CI → merge. Let release automation version it (never hand-edit the version).
   `feat`/`fix` cut a release; `docs`/`chore`/`refactor` don't. Land all files of a
   change in **one commit** so CI never sees a half-applied state.
5. Credit outside contributors, forks and testers in the commit, the target comment and
   the announcement. For a bug report, reply with before/after evidence.

## Project profile

Fill these in for the project you drop this skill into (or point at the doc that has them).

```
PATCH PACKAGE ROOT : <e.g. patches/src/main/kotlin/<owner>/morphe/patches/<app>/>
EXTENSION ROOT     : <e.g. extensions/extension/src/main/java/<owner>/morphe/extension/<app>/>
R8 KEEP FILE       : <e.g. extensions/proguard-rules.pro>
COMPAT FILE        : <per-app Constants.kt / AppCompatibilities.kt>
FORM FACTOR        : <TV | MOBILE>
SEAM NOTES / INDEX : <docs/SEAM_MAP.md, drift checker command, or none>
BUILD CREDS        : <how Gradle gets the Morphe GitHub Packages token>
MORPHE CLI JAR     : <path>
APK MERGER         : <APKEditor.jar path>
DECOMPILER         : <apktool / jadx paths; smali search tool (rg, codesearch, ...)>
KEYSTORE           : <stable signing keystore path>
ADB                : <full adb path if not on PATH>
TEST DEVICE        : <model, ABI(s) it can run, adb address; any device-health script>
STATIC INDEX       : <seam scanner / codesearch index and how to query it, or none>
NATIVE ENGINES     : <hook .so / Frida script sources and their host tests, or none>
SHELL QUIRKS       : <e.g. commands must work in Windows cmd / PowerShell>
RELEASE            : <semantic-release on main? commit types that release>
```
