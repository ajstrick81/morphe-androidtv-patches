# Branch archive (cleanup of 2026-09-23)

On 2026-09-23 the repo's 32 stale branches were archived as git tags and then
deleted, leaving `main` as the only long-lived branch. **No commit was lost:**
every branch tip lives on as the tag `archive/<branch-name>`.

Any reference material on those branches that had never reached `main`
(docs, analysis notes, probes, runbooks, toolkits) was copied into `main` in
the same cleanup. Abandoned patch *code* (patches that never shipped, or were
deliberately removed) was **not** copied, so it can't end up in a release. It
stays in the tags below.

## Restoring a branch

```sh
git fetch origin 'refs/tags/archive/*:refs/tags/archive/*'
git push origin archive/<branch-name>:refs/heads/<branch-name>   # recreate on GitHub
# or just look around locally:
git checkout archive/<branch-name>
```

On GitHub you can also browse any tag from the branch/tag picker.

## Archiving more branches later

The monthly **Stale branch report** workflow opens (or updates) an issue
labelled `stale-branches` that lists branches with no commits in 30+ days.
To archive some, run Actions → **Archive branches** with their names
(`dry-run` first, then `execute`), then add them to the tables below.

## Why the old branches looked "hundreds of commits ahead"

`main`'s history was rewritten on 2026-08-28. Its oldest commit is
`fix(paramount): PTS-align live sports slate…` (#139). Branches created before
then share no ancestor with the new `main`, so GitHub showed them as 600–900
commits ahead and marked many older PRs "closed, not merged" even though their
content had landed. Before deleting anything, every file on those branches was
compared against `main`. Everything that was on the pre-rewrite `main` is on the
current `main`.

## What each archived branch held

**Research/reference.** The unique content was copied into `main`:

| Tag `archive/…` | Last commit | Copied into `main` |
|---|---|---|
| `claude/prime-video-continuation-kaplat` | 2026-07-23 | `experimental/native-adstrip-toolkit/`, `experimental/primevideo-research/2026-07-23_continuation/` |
| `claude/primevideo-interception-handoff-pxhsn0` | 2026-07-25 | `experimental/primevideo-research/2026-07-25_interception-handoff/` |
| `claude/scte35-youtube-tv-signaling-vyy0cy` | 2026-08-22 | `docs/SCTE35_AD_SIGNALING_REFERENCE.md`, `docs/YOUTUBE_TV_*`, `experimental/youtubetv-scte35/`, `testing/youtubetv-capture-runbook.md` (the YouTube TV patch code stays in the tag) |
| `claude/youtube-tv-apkm-decompile-hb84gr` | 2026-08-19 | `docs/analysis/youtubetv/` (YouTube TV patch code stays in the tag) |
| `claude/powershell-atv-youtube-upload-0m7mg2` | 2026-08-19 | `docs/analysis/youtube-tv/711300320/*.md` (the APK split and patch code stay in the tag) |
| `claude/onn-usb-install-method-zr8qd7` | 2026-08-24 | `docs/ONN_WAYNE_RTD1325_ROOT_GUIDE.md`, `testing/onn-wayne/` |
| `claude/twitch-ad-blocking-techniques-x0pi28` | 2026-08-14 | `docs/twitch-ad-delivery-map.md`, `experimental/twitchatv-ad-probe/` |
| `claude/netflix-household-android-tv-bou10v` | 2026-08-23 | `experimental/netflix-household-loadhook/lolomo_probe.js`, `experimental/netflix-native-adstrip/frida/ad_drift_probe.js` |
| `claude/paramount-patch-install-guide-65v2vk` | 2026-08-23 | `experimental/live-dai-probe/`, `testing/scripts/{capture-dai.sh,parse-dai-probe.py}` (`DaiProbePatch.kt` stays in the tag) |
| `claude/toolkit-cross-apk-compat-ku719r` | 2026-07-23 | `testing/capture-runbook.md`, `testing/scripts/{capture.sh,analyze_pcap.py}` |
| `claude/morphe-cli-test-env-di231x` | 2026-07-02 | `docs/patching-techniques.md` |
| `claude/morphe-attribution-tracking-qcwmug` | 2026-07-23 | `docs/REFERENCES.md` |
| `claude/spotilol-project-research-tgjtzh` | 2026-07-29 | `docs/ADJACENT_PROJECTS.md` |
| `docs/netflix-loadhook-abi` (PR #176) | 2026-09-15 | Merged: `experimental/netflix-household-loadhook/` ABI decode |
| `experiment/paramount-slate-manifest-continuity` | 2026-08-28 | Merged: `experimental/paramount-slate-continuity/` (failed experiment, kept as a record) |

**Abandoned or superseded code.** Nothing copied; the tag is the record:

| Tag `archive/…` | Last commit | Notes |
|---|---|---|
| `feat/primevideo-phone-on-tv` | 2026-07-26 | Prime Video *phone* app on TV (D-pad controls, density, VMAP/AdPlan skips). Never shipped |
| `claude/purple-tv-android-tv-ke9wrl` | 2026-07-28 | Twitch phone-app ad patch, cross-checked against Purple TV. The repo went ATV-only (#128) |
| `claude/twitch-atv-webview-adblock` | 2026-08-11 | Twitch ATV WebView ad-block (PR #101, landed). Its only files not in `main` are the old Twitch phone patch, removed on purpose in #128 |
| `claude/optimistic-cannon-a521v7` | 2026-08-20 | Twitch ATV greeting/attribution tweak. Its only files not in `main` are the removed Twitch phone patch (#128) |
| `feat/hbomax-strip-stitched-ad-periods` | 2026-08-26 | HBO stitched-period strip. Superseded by the ad-free FALLBACK stream (#137) |
| `claude/intelligent-edison-67tjpu` | 2026-06-23 | Early MLB "Commercial Break" overlay |
| `claude/upbeat-heisenberg-noys1i` | 2026-07-07 | MLB manifest marker census |
| `claude/fork-analysis-java-94e5dn` | 2026-07-06 | Prime Video DNS rules. The DNS layer was removed as obsolete (#79) |
| `claude/readme-tubi-apk-info-y1lsvw` | 2026-07-20 | Tubi README bump (landed via #69) plus old DNS files |
| `claude/vix-apk-patch-analysis-xrhhqe`, `feat/vix-4.47.2-support` | 2026-07-12 | ViX 4.47.2 support (landed via #54) |

**Already fully in `main`.** Nothing unique:

`dev` (old prerelease channel, last used 2026-06-26),
`claude-push-test-1782171992`, `chore/espn-readme-and-desc`,
`feat/espn-live-slate`, `fix/paramount-harden-fingerprints-1619`,
`fix/paramount-slate-revert-hotpath`.

## 2026-11-01 batch (monthly stale report, issue #291)

Nine branches flagged by the monthly **Stale branch report** (no commits in
30+ days) were archived + deleted. They predated the 2026-08-28 history
rewrite, so GitHub showed them as ~1000 commits ahead; compared by file
content, each held only **older versions of files `main` has since evolved
past** (pre-26.12.1 Disney fingerprints, pre-rewrite `killads.js`, older
`SEAM_MAP`, etc.) plus one byte-identical, superseded scaffold
(`extensions/.../peacock/ads/OkHttpWorkaroundInterceptor.kt`, removed from
`main` on purpose — the `OkHttpWorkaroundInterceptor` name on `main` refers to
Peacock's own app class, a fingerprint target). All the shipping work these
branches represent (RaiPlay #217/#220, ESPN scoreboard #221, Netflix #212 via
#250, Peacock 7.10.102) already landed on `main`. Nothing copied; the tag is
the record.

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `claude/github-repo-cleanup-dpn5fl` | `a15e721b` | 2026-09-24 | Pre-rewrite repo-cleanup snapshot; superseded |
| `fix/seam-map-case-index` | `c87e45a6` | 2026-09-25 | Older seam-map; `main`'s is newer |
| `claude/sleepy-ramanujan-52uk53` | `518b6085` | 2026-09-26 | Older patch tree snapshot |
| `feat/raiplay-skip-ads` | `47cac2f7` | 2026-09-27 | RaiPlay skip-ads shipped via #217/#220 |
| `feat/espn-scoreboard-card` | `d53b6b74` | 2026-09-28 | ESPN scoreboard seam shipped via #221 |
| `chore/smali-search-tool` | `12ba5c2c` | 2026-09-28 | Older smali-search snapshot |
| `fix/netflix-212-fastadv` | `cb03d71e` | 2026-09-29 | Netflix #212 shipped via #250 |
| `fix/peacock-v7.10.102` | `59a55074` | 2026-10-02 | Peacock 7.10.102 bump, landed |
| `fix/peacock-live-dai-origin-swap` | `4b850a2b` | 2026-10-02 | Peacock LIVE DAI origin-swap research; VOD shipped via #228 |

`claude/jev-implementation-analysis-kwhty2` was on the same report but **kept**:
it has an open PR (#207) and unique tooling not on `main` (`.claude/hooks/`
secret-guard hooks + tests, `scripts/check_docs.py`). Resolve #207 before
archiving it.

## 2026-11-08: `feat/fawesome-20.8` (issue #257)

Archived on purpose rather than merged. The branch re-anchored Fawesome's ad
and update-prompt seams for 20.8 and the work itself was sound — the patches
compiled, CI was green, both applied to the 20.8 APK and all three injections
were confirmed in the patched dex.

It was dropped because of what the APK turned out to be. Fawesome 20.8 (build
200, the `com.future.moviesByFawesomeAndroidTV` package on APKMirror) is the
**phone/tablet build**, not an Android TV one: its manifest requires
`android.hardware.touchscreen`, pins activities to `sensorPortrait`, and has no
`LEANBACK_LAUNCHER` category. Installed on the Onn 4K Plus it rendered as a
608×1080 portrait window letterboxed on a 1920×1080 screen, the D-pad did
nothing, and it showed a "long press any movie to share" phone interstitial.
19.7 (the known-good TV build) requires no touchscreen and declares no
orientation at all. This repo does not support phone/tablet APKs, and shipping
a "Skip ads (v20)" patch against one would only create confusion about what
Fawesome support means.

19.7 remains the newest Android TV release and the supported target: `Skip ads`
+ `Disable update prompt` were re-verified on-device on 2026-11-08 (correct TV
layout, D-pad focus, no update nag, no pre-roll, clean next-video transition).

Also on the tag, and **not** copied to `main`: a `docs/seam-map/overlay.json`
entry for Fawesome (the app has none, so its seam map renders as `_unknown_`).
It was written around the 20.8 seams, so it needs rewriting for 19.7/20.1
before it belongs on `main` rather than being lifted across as-is.

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `feat/fawesome-20.8` | `fdfda337` | 2026-11-08 | Fawesome 20.8 seams; 20.8 is the phone build, out of scope |

## 2026-11-22: leftovers from the 2026-10-30 PR triage

The 2026-10-30 triage listed 16 branches for archiving. Nine of them were
archived in the 2026-11-01 batch above; these seven were still live and were
archived + deleted on 2026-11-22 with the **Archive branches** workflow. Each
tip was confirmed as its tag before the branch was deleted.

**Already in `main`.** Merged PRs, or superseded by newer `main` code; nothing
unique on the branch:

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `fix/hbomax-speed-remote-258` | `c448b8d7` | 2026-10-29 | Merged #277 |
| `raiplay-501-live-fix` | `9447223d` | 2026-10-28 | Merged #271 |
| `fix/tubi-10.40.5000` | `6ac45f6b` | 2026-10-22 | Merged #256 |
| `feat/f1tv-uhd` | `a4094ef1` | 2026-10-16 | Merged #245 |
| `claude/practical-mayer-dp16pq` | `583934b7` | 2026-10-04 | Merged #231 |
| `fix/netflix-212-reminify` | `a35256ba` | 2026-10-06 | No PR. Its V3 re-minify ad-kill (#212) shipped via #250; `main`'s `killads.js` has it plus a newer stability layer |

**Abandoned or superseded code.** Nothing copied; the tag is the record:

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `feat/netflix-async-scan-scheduler` | `c4aee4b3` | 2026-10-11 | PR #240 (closed). Async-scan scheduler for the household prompt (#237). Household/ad-drift work shipped another way via #250/#261; #237 closed. Idea credited to @phly95 in project notes |

## 2026-12-03: stale branch report #364

Seven of the eight branches in the December report were archived + deleted
with the **Archive branches** workflow (dry run, then execute). Each tip was
confirmed as its tag before the branch was deleted. The eighth,
`claude/jev-implementation-analysis-kwhty2` (PR #207, closed unmerged: docs
link checker, guard-hook fixes, commit-secret CI job), was left live for a
decision. On 2026-12-07 its checker, guard hooks, tests and CI job were
carried onto a fresh branch off `main` (with the dead links it found fixed on
current `main`); its personal setup notes were left out. It was then archived
like the others.

The report showed these as "1000+ commits not on main". That was a bug in the
report (a depth-1 checkout of `main`, so no merge base was found), fixed in the
same change as this entry. The real counts were 0–4.

**Already in `main`.** Merged PRs, or the same change landed another way:

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `fix/pv-260-rego-reassembly` | `a531e13a` | 2026-10-28 | Merged #263 |
| `fix/pluto-v17-pause-beacons` | `4a88cefc` | 2026-11-01 | Merged #294 |
| `fix/pluto-v17-skipads-name` | `361f64da` | 2026-11-01 | Merged #281 (the "Skip ads (v17)" rename, #279) |
| `ci/upload-mpp-artifact` | `c897030e` | 2026-11-01 | Merged #295 |
| `claude/jev-implementation-analysis-kwhty2` | `977c20d2` | 2026-09-25 | PR #207 (closed). Docs link checker, both guard hooks with tests, and the Repo checks CI job carried into `main` on 2026-12-07 ([#364](https://github.com/ajstrick81/morphe-androidtv-patches/issues/364)); personal setup notes left out |
| `hbo-remove-ad-periods-51` | `7f50782d` | 2026-10-28 | PR #270 (closed). Superseded by Joker4Life12's revised fork PR #285, which shipped `HBORemoveAdPeriodsPatch` with credit in NOTICE |

**Abandoned or superseded code.** Nothing copied; the tag is the record:

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `pluto17-support` | `4b89800e` | 2026-10-28 | PR #269 (closed). AllGray's Pluto 17.x ad removal. `main` shipped its own **Skip ads (v17)** for the same version (#251, #294, #319), so merging both would have shipped competing patches. Still open to a small PR making **Clone** work on both 5.66.0-leanback and 17.x |
| `fix/pluto-v17-midroll-diagnostic` | `7e2bdff7` | 2026-10-31 | No PR. Debug logging of v17 DASH period classification to find the #284 mid-roll leak; #284 closed 2026-11-02 |

## 2026-12-20: Netflix -14 test branches (#385)

Archived + deleted with the **Archive branches** workflow (dry run, then
execute) once the -14 dialog patch shipped. Both only trailed `main`.

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `test/netflix-minus14-patch` | `d41d758a` | 2026-12-19 | Test build of **Suppress Netflix -14 dialog** for forumaster's device run (#385). The patch shipped opt-in in #407 (v1.72.0) |
| `docs/netflix-minus14-workaround` | `cfd149a0` | 2026-12-19 | Pushed here by mistake; its -14 workaround docs landed in `main` through #402 |

Still live, because testers are using their CI builds: `test/pv-live-slate-diag`
(Prime Video live-slate diagnostic logging, #381) and `test/netflix-ashmem-scan`
(Netflix scanner A/B test build, #376). Archive them when those issues settle.

## 2026-12-20: finished and superseded branches

A full audit of the 59 remote branches (`main` included). 55 were archived + deleted with the
**Archive branches** workflow (dry run, then execute). Each tip was confirmed
as its tag before the branch was deleted.

**Merged PRs.** Each tip was the head of a merged PR, so all of it is in `main`:

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `ccr-03d9392d-xe8vfs` | `b9954862` | 2026-12-13 | Merged #391 |
| `ccr-7afebf4b-0qfr44` | `9531d8f0` | 2026-12-13 | Merged #394 |
| `ccr-b9b1a3b1-ug9mxy` | `1ec2734d` | 2026-12-16 | Merged #396 |
| `chore/claude-skills` | `c229e297` | 2026-11-27 | Merged #348 |
| `chore/issue-template-table` | `260613cf` | 2026-11-22 | Merged #344 |
| `chore/netflix-168-cleanup` | `a5015268` | 2026-11-26 | Merged #347 |
| `chore/repo-checks-from-jev-branch` | `04f379bb` | 2026-12-07 | Merged #379 |
| `ci/stale-report-full-history` | `0a259ee4` | 2026-12-03 | Merged #365 |
| `claude/mediasetspain-firetv-179744765930714` | `972df11a` | 2026-12-16 | Merged #398 |
| `claude/readme-patch-source-17973893464148` | `d9e66941` | 2026-12-16 | Merged #397 |
| `docs/androidmediashell-yttv-notes` | `4b353fcf` | 2026-12-03 | Merged #367 |
| `docs/archive-fawesome-20.8` | `b84e6b1d` | 2026-11-08 | Merged #312 |
| `docs/branch-archive-2026-10` | `b46c8d35` | 2026-11-22 | Merged #287 |
| `docs/iplayer-helper-setup` | `362e81b8` | 2026-12-07 | Merged #380 |
| `docs/manager-2.5-requirement` | `e98ac6c7` | 2026-11-30 | Merged #359 |
| `docs/mediaset-download-link` | `4eddeaa7` | 2026-11-18 | Merged #331 |
| `docs/netflix-317-frida-upgrade-finding` | `f67547f9` | 2026-12-04 | Merged #368 |
| `docs/netflix-readme-tips` | `4bdef3e1` | 2026-11-28 | Merged #351 |
| `docs/onn-truehd-reference` | `657b9214` | 2026-11-19 | Merged #329 |
| `docs/readme-banner` | `3fb467c2` | 2026-11-30 | Merged #355 |
| `docs/readme-version-refresh` | `e9427b15` | 2026-11-13 | Merged #327 |
| `docs/vix-readme-4.52.0` | `3cea4e9f` | 2026-11-10 | Merged #318 |
| `feat/hbomax-7.14.0.69-target` | `34a5fc5b` | 2026-11-07 | Merged #288 |
| `feat/mediaset-8.1.20` | `91ba4c01` | 2026-11-19 | Merged #332 |
| `feat/mediaset-infinity-skip-ads` | `a14c667b` | 2026-11-18 | Merged #330 |
| `feat/paramount-17.3.0-experimental` | `e56d6947` | 2026-11-12 | Merged #324 |
| `feat/primevideo-6.24.15-adbreak-locate` | `77e97ccc` | 2026-12-11 | Merged #386 |
| `feat/primevideo-6.24.7-stable` | `ad31d591` | 2026-11-22 | Merged #343 |
| `feat/primevideo-live-slate` | `165df286` | 2026-12-11 | Merged #389 |
| `feat/pv-arm64-hook` | `fd7603be` | 2026-11-07 | Merged #310 |
| `feat/pv-v16-experimental-targets` | `2212d688` | 2026-11-07 | Merged #309 |
| `feat/pv-v16-inline-adbreak` | `d4d6196f` | 2026-11-07 | Merged #311 |
| `feat/vix-4.52.0` | `6826310f` | 2026-11-10 | Merged #316 |
| `fix/hbomax-speed-51-audio-314` | `9fd920d6` | 2026-11-23 | Merged #345 |
| `fix/mlb-361-manifest-rewrite` | `17d294cc` | 2026-12-01 | Merged #362 |
| `fix/netflix-317-snapshot-scanner` | `72f68a51` | 2026-12-03 | Merged #366 |
| `fix/netflix-rearm-after-wake` | `c97cd1a7` | 2026-12-10 | Merged #375 |
| `fix/pluto-298-interludes` | `91e46a3d` | 2026-11-10 | Merged #319 |
| `fix/pluto-300-v17-timeline` | `c5af0d5c` | 2026-11-07 | Merged #308 |
| `fix/pluto-566-content-id-and-mute` | `693b635d` | 2026-12-08 | Merged #377 |
| `fix/pluto-v17-continue-watching` | `c6a0ed34` | 2026-11-25 | Merged #346 |
| `fix/pv-352-first-item-split` | `e895429f` | 2026-12-01 | Merged #363 |
| `fix/pv-stadium-slate-fit` | `9325cbe4` | 2026-12-12 | Merged #392 |
| `fix/youtubetv-gmscore-root-toast` | `64d7dae9` | 2026-12-09 | Merged #383 |
| `peacock/drop-blocked-versions` | `0e34631a` | 2026-11-22 | Merged #276 |

**Already in `main`, abandoned or superseded.** Nothing copied; the tag is the record:

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `docs/androidmediashell-yttv-followup` | `8ff8e84a` | 2026-12-03 | No PR. No diff against `main`: its notes landed with #367 |
| `fix/netflix-killads-reeval-watchdog` | `580456f4` | 2026-12-04 | PR #369 (closed). Re-evaluation watchdog for `killads.js`, superseded by the REARM-after-wake fix (#375) |
| `fix/netflix-317-safe-scan` | `7a51cc0d` | 2026-11-20 | No PR. Safer scan ranges for #317, superseded by the snapshot scanner (#366) |
| `twitch-adfree-token` | `34442b25` | 2026-11-22 | PR #268 (closed). lennartabeln's ad-free playback token swap and speed controls. Closed because the Twitch TV APK hasn't changed in over a year and the PR had no device test; the work lives on in [lennartabeln/morphe-androidtv-patches](https://github.com/lennartabeln/morphe-androidtv-patches) |
| `fix/pluto-298-300-main` | `9843ba5d` | 2026-11-07 | No PR. Early port of the leanback ad-break hooks to Pluto v17, superseded by #308, #319, #346 and #377 |

**Research copied into `main` first (#412), then archived.**

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `experiment/netflix-317-scan-trace` | `d8ec6b09` | 2026-11-17 | No PR. #317 scan-trace diagnostic, now in [`experimental/netflix-317-scan-trace/`](../../experimental/netflix-317-scan-trace/README.md). #317 was fixed by #366 |
| `feat/paramount-17.3-ima-gate` | `f1c1d13f` | 2026-11-09 | No PR. Paramount+ 17.3.0 recon (now [`docs/analysis/paramount/`](../analysis/paramount/recon-17.3.0.md)), the Onn CMA guide [`docs/ONN_PLAYBACK_HEALTH_CMA.md`](../ONN_PLAYBACK_HEALTH_CMA.md), its audit handoff and `testing/scripts/devicehealth.sh`. Its patch code was not taken; 17.3.0 shipped through #324 |
| `feat/mediaset-infinity` | `ba5b288c` | 2026-11-14 | No PR. 8.1.13 recon notes, now in [`docs/analysis/mediasetinfinity/`](../analysis/mediasetinfinity/README.md). Its candidate patch was replaced by #330 |

**Open PRs merged, then archived.**

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `chore/patch-skill-refresh` | `d11aee99` | 2026-12-11 | Merged #387 |
| `docs/primevideo-live-nba-capture` | `4b7d120e` | 2026-12-11 | Merged #388 |

Still live: `test/pv-live-slate-diag` (#381) for a tester's CI build. Archive it when that issue settles.

**Later the same day.** `test/netflix-ashmem-scan` was archived once its two test builds had done their job:

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `test/netflix-ashmem-scan` | `e715845f` | 2026-12-20 | #376 test builds for forumaster's AFTKA runs. `821fc4d`: the scanner skips ART's ashmem heap, shipped in #409 (v1.72.1). `e715845`: V3 follow-up off on Amazon ARM32, shipped in #415 (v1.72.3) |

## Cleanup of 2026-12-24

**Merged through their PRs.** Nothing on these branches is missing from `main`.

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `fix/netflix-376-followup-off-amazon` | `4833ef2c` | 2026-12-20 | Merged #415 (v1.72.3) |
| `fix/netflix-414-pause-ad-foreground` | `058d759f` | 2026-12-22 | Merged #416 (v1.72.5) |
| `docs/archive-netflix-ashmem-scan` | `7cd2a390` | 2026-12-20 | Merged #417 |
| `ci/actions-node24` | `bcb11f3c` | 2026-12-22 | Merged #418 |
| `chore/drop-mlbtv-foxone` | `3dd48db2` | 2026-12-22 | Merged #421 (v1.72.4) |
| `feat/netflix-13.2.3-27285` | `8149ea7e` | 2026-12-22 | Merged #423 |
| `experiment/netflix-13.2.3-audit-fixes` | `e956fd64` | 2026-12-22 | Merged #424 |
| `docs/netflix-414-standby-findings` | `bf607564` | 2026-12-24 | Merged #425 |
| `ci/smaller-build-artifacts` | `32c01c88` | 2026-12-24 | Merged #426 |

**Never merged.**

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `feat/netflix-420-firetv-launch-target` | `de1369dc` | 2026-12-22 | No PR. Opt-in patch that made the Netflix clone report itself to the Fire TV launcher. Fire TV rejected it (#420). What was learned is in [`experimental/netflix-420-firetv-launch-target/`](../../experimental/netflix-420-firetv-launch-target/README.md) |

Still live for testers: `test/netflix-414-evalprobe` (#414), `test/pv-live-slate-diag` (#381) and
`test/peacock-404-unblock-cdn` (#404).

## Cleanup of 2026-12-29

**Merged through their PRs.** Nothing on these branches is missing from `main`.

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `chore/check-version-targets` | `3a2c2869` | 2026-12-24 | Merged #428 |
| `chore/readme-target-check` | `1f9a9ef5` | 2026-12-25 | Merged #429 |
| `fix/netflix-household-adkill-order` | `e6fff757` | 2026-12-25 | Merged #430 (v1.73.0) |
| `feat/netflix-13.2.3-experimental` | `2fe3c198` | 2026-12-25 | Merged #431 (v1.73.0) |
| `fix/netflix-414-pause-page-retry` | `d174399e` | 2026-12-27 | Merged #432 (v1.73.1) |
| `fix/netflix-pause-route-in-window` | `4fc7ee4b` | 2026-12-28 | Merged #436 (v1.73.2) |

**Superseded.**

| Tag `archive/…` | Tip SHA | Last commit | Notes |
|---|---|---|---|
| `ccr-bdc75f81-glbsa1` | `c541935c` | 2026-12-20 | Merged in parts (#401 to #413). Its last commit is an early draft of the pause-ad and foreground checks for #414, which shipped in a different form in #416 (v1.72.5) |

Still live for testers: `test/netflix-376-abortlog` (#376), `test/pv-live-slate-diag` (#381),
`test/peacock-404-unblock-cdn` (#404), `test/netflix-no-clone` (#420), `test/pv-pause-ads` (#352)
and `feat/youtubetv-microg-8` (PR #434). `test/netflix-414-evalprobe` and
`fix/pv-live-slate-startup` have done their job and can go in the next cleanup.
