---
name: "morphe-atv-patch"
description: "Use for any patch work in ajstrick81/morphe-androidtv-patches: writing, fixing or re-targeting a Morphe patch; a new app version or broken fingerprint; a new ad seam or new Android TV app; a GitHub issue saying ads came back, an app crashes, spins or won't install after patching; VerifyError or patch-abort failures; and native ad-kill work (Netflix Frida gadget killads.js, Prime Video libpvhook.so)."
---

# Morphe Android TV patch workflow

For work in `ajstrick81/morphe-androidtv-patches` (Morphe patcher 2.x, Kotlin, GPL-3.0).
Read `.claude/CLAUDE.md` first: it holds the project philosophy (growth mindset, ownership)
and repo conventions, and it wins over this skill if they ever disagree. Tool paths, the
device address and the full loop live in `docs/AGENT_PATCH_WORKFLOW.md` and `CLAUDE.local.md`.

Load a reference file when you reach its stage:

| File | When |
|---|---|
| `references/seam-discovery.md` | Path B: new app or new ad surface |
| `references/native.md` | Anything touching `killads.js`, `libgadget*.so`, `libpvhook.so` or another `.so` |
| `references/device-testing.md` | Build, patch, install, verify, debug a failure |

## Step 0: before any patch work

1. `git fetch origin` and check `git log --oneline HEAD..origin/main -- <app patch dir>`.
   Local branches drift behind `origin/main`, and a fix may already have shipped (#229).
2. **If it starts from an issue or user report:** read it for the exact title, episode,
   timestamps, device, region and steps. Reproduce *that* on the TV, not a convenient stand-in,
   and capture matching evidence (logcat, manifest) before editing. Reproduce on the **stock**
   app too when a patched build "loses" something (#334). After the fix, re-test the same title
   and report before/after against the reporter's own numbers. Check what device they're on:
   the onn coffey is 32-bit only, so a 64-bit report (Shield, Google TV Streamer, Fire TV Cube)
   can't be reproduced on it.
3. **Static analysis goes through SeamHunter first.** Scans live at
   `E:\Morphe\seamhunter-testbed\<pkg>\<ver>.autopsy`. Read its `report.md`, then confirm the
   few methods you need with `autopsy show|xref|strings|fp|class|impl "<dir>" ...`
   (`E:\Tools\apk-autopsy\bin` on PATH). No scan yet? `autopsy scan <apk|apkm> -o <that dir>`
   on the **stock** store build. For drift, `autopsy diff <old> <new>` lists renames and drifted
   seams. Decompile with apktool only when the index can't answer. Seams in a report are leads,
   not proof.

## Pick the path

1. **App updated, patch broke or needs a new target** → Path A (drift).
2. **Same app, new ad surface** (pause ads, live breaks, overlay) → Path B, from step B2 in
   `references/seam-discovery.md`.
3. **New app** → Path B from the top.
4. **Native engine** (Netflix, Prime Video v16, any `.so`) → whichever path fits, plus
   `references/native.md`.

## Path A: version drift

1. Get the stock `.apkm` (Android TV build). Scan or decompile it (Step 0). Never commit APKs
   or `decompiled/`.
2. Run the drift checker before touching code:
   `node scripts/seam-map/check.mjs <app> <apktool-dir>`
   If a class is `CLASS_MISSING` after an R8 rename, rerun with
   `--deep --ref <last-good-apktool-dir>`; the renamed class keeps its `.source` file name and
   ranks first. `autopsy diff` gives the same answer from two scans.
3. Read each status:
   - `OK` on every seam → usually zero code changes; only add the `AppTarget`.
   - `SIGNATURE_CHANGED` / `FLAGS_CHANGED` / `STRINGS_MISSING` → re-anchor the fingerprint on
     something stable (Fingerprint rules).
   - `UNVERIFIABLE` → custom matcher; confirm with `autopsy fp` (match count) or
     `scripts/smali-search/esm.sh` (`esm index <dir>` once, then `esm code '<regex>' <dir>`).
4. Diff the patched method against the last good build. Instruction-identical bodies are worth
   stating in the target comment.
5. Native code drifts too, and the drift checker can't see it: a pinned address or byte
   pattern silently stops matching. See `references/native.md`.
6. Add the target (Compatibility rules), build, device-test, then Finish.

## Fingerprint rules

- **Verify in smali, never trust jadx names.** jadx invents deobfuscated names that don't exist
  in the bytecode.
- Match **structure and stable references**, not obfuscated names: return type, parameter
  types, access flags, and references to SDK APIs that R8 can't rename (e.g.
  `Lcom/google/ads/interactivemedia/v3/api/AdsManager;->start()`).
- The `strings` parameter only scopes to the target method body, not sibling methods. To pin a
  method by something elsewhere in its class, use a `custom = { method, classDef -> ... }`
  guard (e.g. "the class that also has a method returning `AdsRequest`").
- Make it unique: `autopsy fp` reports the match count. A loose match patches the wrong method
  silently.
- Avoid pinning an R8 name (`Lv8/x;->y`). If you must, give that patch its own pinned
  `Compatibility` listing only that build, with a comment saying why (see
  `DISNEY_PLUS_TV_HOUSEHOLD_PINNED`).
- Comment each fingerprint with: the hook number, the concrete method on the current build, why
  it's unique, and why patching it is content-safe. Follow `rte/ads/Fingerprints.kt` as the
  house style.

## Patch rules

- Use `methodOrNull?.` so a future miss degrades gracefully. The eager `.method` aborts the
  whole patch on a miss (the cause of #289), and `try/catch` around it isn't reliable because
  some fingerprints resolve outside `execute {}`. Use `.method` only when a miss must be fatal.
- `implementation!!.instructions.clear()` throws `UnsupportedOperationException`. To neuter,
  prefer Morphe's `returnEarly()` / `returnEarly(false)` / `returnEarly(0)`, which produce
  verifier-correct returns per type, or prepend `addInstructions(0, "return-void")`.
- Hand-written smali that returns objects must be verifier-correct for the declared return type
  (e.g. `const/4 v0, 0x0` / `new-array v0, v0, [J` / `return-object v0` for an empty `long[]`).
  Check register count. `VerifyError` with `type=Undefined`/`Conflict` = wrong type or register.
- **Two patches inserting at index 0 of the same method with internal `:labels`** → `VerifyError:
  invalid branch target`. Use `addInstructionsWithLabels(0, ..., ExternalLabel("x",
  method.getInstruction(0)))`, and device-test with both patches enabled. CI only compiles, so
  it can't catch this.
- IMA empty-request trick: the `StreamRequest` impl class and the VOD/Live type constants are
  obfuscated per app (MLB: `zzdm` + `zzafs->zzd` VOD; `zzcx` was the pause-ad class). Verify
  from the app's own `createVodStreamRequest` bytecode, never from another app.
- Patch `name` is the user-facing identity; renaming it breaks users. Packages can move freely.
  All code lives under `ajstrick81.morphe.patches.<app>`; never add code under `app.morphe.*`.
- Logic beyond a one-line hook goes in a Java extension
  (`extensions/extension/src/main/java/ajstrick81/morphe/extension/<app>/`), with a `-keep` rule in
  `extensions/proguard-rules.pro` if only smali calls it. Extensions **fail open**: on a failed
  lookup, keep the app's original value and log why.
- Description must be honest about scope (what's removed, what isn't, e.g. "Live DAI is not
  affected"). Anything beyond ad removal (clones, household prompts, origin blocks, TLS/cert
  overrides, region inputs) is opt-in and states its trade-off. No project-owned servers,
  analytics or telemetry.
- **Emit a patch-evidence log line** (local logcat only) saying what the hook decided, including
  when and why it did nothing. Drift then shows up as "evidence quiet, device signature present".

## Compatibility rules

- Targets go in the app's `shared/Constants.kt` or `shared/compat/AppCompatibilities.kt`,
  **newest first**. `AppTarget` matches `versionName` verbatim.
- Every `Compatibility` sets `formFactor = FormFactor.TV`. Left out, it defaults to `MOBILE`, and
  Morphe Manager 2.9.0 then drops these patches for a TV APK whenever a phone source patches the
  same package (#353). APK download helpers also use it to fetch the TV build.
- A new build is `AppTarget("<ver>", isExperimental = true)` until device-tested. The comment
  above it records: device + ABI (onn 4K Plus, armeabi-v7a, unless a user tested elsewhere:
  credit them), date, what was verified, and what was not (say so explicitly when arm64 is
  unverified).
- Remove builds the service has cut off server-side rather than leaving them listed (Disney #302).
- If one patch misbehaves on a build the others support, give that patch its own `Compatibility`
  excluding the build (see `HBO_TV_ORIGIN_BLOCK_SAFE`).

## Build and test (summary)

Full detail, traps and debugging in `references/device-testing.md`.

- **Plan before you build.** Finish all edits and verify the core assumption (smali, SeamHunter,
  Ghidra/r2, prior device logs) first. If it's unproven, put diagnostics in the *same* build. Aim
  for one build, one install, one verification pass.
- Gradle: `export GITHUB_ACTOR= GITHUB_TOKEN=` (or real creds) before `./gradlew`, and check its
  exit code: on failure the CLI patches with the stale `.mpp` and still says "Applied". Pick the
  newest `.mpp`, never a hard-coded version.
- Merge the `.apkm` with APKEditor; patch with the CLI from `E:\Tools`; re-sign with
  `testing/keystore/morphe.keystore` so `adb install -r` keeps the login.
- adb: always `/e/Android/Sdk/platform-tools/adb.exe` from Git Bash (bare `adb` isn't on PATH).
  Commands you hand Adam to run himself should be PowerShell.
- Install path users follow: `.apkm`, Morphe Manager, "Optimize for device architecture" off.

## Done means

Don't call a patch done, or say "works", until every line holds:

- [ ] `origin/main` checked; no duplicate fix.
- [ ] Gradle exit 0; newest `.mpp`; `Applied: <name>` for every patch in the CLI log.
- [ ] Launches; crash scan clean (`FATAL|AndroidRuntime|VerifyError|NoClassDefFound|UnsatisfiedLink`).
- [ ] Device health checked before and after playback (CMA not starved).
- [ ] **Patch-evidence line seen in logcat**, not just "Applied", and for native kills it landed
      before the first title or pause, from a cold start, with opt-in patches on and off.
- [ ] A title that showed the ad on the old build is clean on the new one.
- [ ] Played **past the first mid-roll**; seeking across a former break works; pause/resume OK.
- [ ] Test matrix covered: DRM movie, DRM episode, two non-DRM titles from different shows, live
      if the app has it. For an issue: the reporter's exact title.
- [ ] If more than one patch touches a method: tested with all of them enabled.
- [ ] Native change: host test added/passing in CI; both ABIs handled; arm64 status stated.
- [ ] Target comment says what was and wasn't verified; still `isExperimental` until confirmed.
- [ ] Docs updated (Finish).

## Finish

1. Update `docs/seam-map/overlay.json` (mechanism notes, drift history), then regenerate:
   `node scripts/seam-map/extract.mjs && node scripts/seam-map/render.mjs`. Don't hand-edit
   `SEAM_MAP.md`.
2. Update the README status table row (version links to the exact Android TV APKMirror release,
   date), the app's `docs/<APP>_ANNOUNCEMENT.md` and `docs/<APP>_ATV_SYSTEM_DESIGN.md` if it has
   them. Archive superseded Reddit posts under `docs/archive/` rather than deleting.
3. Research and failed experiments go to `experimental/<topic>/README.md` or
   `docs/analysis/<app>/`, recording what was learned.
4. Commit: short-lived branch, PR into `main`. `feat`/`fix` cut a release; use
   `docs`/`chore`/`experiment` when it shouldn't. Give Adam **complete file replacements, not
   snippets**, and land all files of a change in **one commit** so CI never sees a half-applied
   state.
5. Credit outside contributors, testers and forks in the commit (`Co-Authored-By`), the target
   comment and the announcement (e.g. jipjan for PV 6.24.15 #384, the semicoloncolonel fork for
   Pluto v17). Reply on the issue with before/after evidence.
