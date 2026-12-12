# Live-sports break capture runbook (logcat + break marks)

Use this to find an ad-suppression seam for a live-sports stream. You watch the
game, note when each break starts and ends, and logcat runs the whole time.
Afterwards the analyzer lines the logged signals up against your marks. This is
the capture half of `docs/LIVE_SPORTS_AD_SLATE_PLAYBOOK.md`, step 1 ("classify the
ad-delivery model from a real break's logcat").

Everything here is **read-only on the TV**. Nothing clears logcat, installs,
force-stops or changes settings. (Never force-stop CleanFrame: that turns off its
HomeGuard service.)

## Tools

| Script | What it does |
|---|---|
| `scripts/live-capture.sh logcat <dir>` | `logcat -v time` from `E:\Android\Sdk\platform-tools\adb.exe -s 192.168.12.209:5555`, rotated every 30 min into `<dir>/logcat/`. If adb drops, it reconnects and resumes from the last timestamp. It logs the PC-to-device clock offset on each connect. Stops after 6 h at most. |
| `scripts/live-capture.sh health <dir>` | Every 60 s: uptime, `MemAvailable`/`CmaFree`, app pid, the app's `media_session` state and position, resumed activity, app PSS. Full snapshots go to `<dir>/health/`, one-line summaries to `<dir>/health-summary.log`. On a live stream the position is epoch ms, so the summary also prints it as a clock time. |
| `scripts/live-capture.sh stop <dir>` | Writes `STOP`. Both loops exit within a few seconds and the logcat `adb.exe` is killed. |
| `scripts/mark-break.ps1 start\|end\|note ["text"]` | Appends a PC-time mark to `marks.txt` (default dir is tonight's PV folder; pass `-Dir` for another). |
| `scripts/live-break-analyze.py <dir> report\|discover\|timeline` | `report`: per-break table of known signals plus hit-rate and lead time per signal. `discover`: ranks every log template by how much more often it appears around your marks than elsewhere, to find signals nobody has catalogued. `timeline`: the collapsed known-signal timeline. |

Env overrides: `PKG`, `SERIAL`, `ADB`, `ROTATE_MIN`, `HEALTH_SEC`, `MAX_HOURS`.

## Game-night procedure

1. Before tip-off, check the device while **no video is playing**: `CmaFree`
   should be above ~100 MB. If it's far lower after days of uptime, reboot first
   (`docs/AGENT_PATCH_WORKFLOW.md` §6b). A starved device fakes "broken stream"
   symptoms.
2. Start the two loops, each as its own background job (Git Bash, repo root):
   ```bash
   OUT="/e/Morphe/logs/Prime Video/nba-2026-12-11"
   testing/scripts/live-capture.sh logcat "$OUT"
   testing/scripts/live-capture.sh health "$OUT"
   ```
   Run each as the foreground command of a `run_in_background` Bash call. Don't
   `&` them inside one tool call (see the health-monitor memory gotcha).
3. Open the game. Confirm the hook is alive: `PVNativeHook` heartbeat
   (`[hb]` / `PVOBS ...` every 5 s) shows up in the newest `logcat/*.log`.
4. While watching, mark every break edge the moment it hits the screen:
   ```powershell
   .\testing\scripts\mark-break.ps1 start
   .\testing\scripts\mark-break.ps1 end
   ```
   (Or tell the agent "break start" / "break end" in chat and it runs the mark.)
   Add a note for odd ones: halftime, a "we'll be right back" slate, a side-panel
   shop or betting overlay, a squeeze-back or split-screen ad.
5. After the game: `testing/scripts/live-capture.sh stop "$OUT"`, then
   ```bash
   python -I testing/scripts/live-break-analyze.py "$OUT" report   --out "$OUT/report.md"
   python -I testing/scripts/live-break-analyze.py "$OUT" discover --out "$OUT/discover.md"
   ```
   Write the findings to `docs/analysis/<app>/` and update the app's memory note.

## Prime Video: what's already known (before the first live capture)

App `com.amazon.amazonvideo.livingroom` 6.24.15+v16.0.1.422, patched with v1.64.0
(experimental), signed with the 49c0 key. Its hook was confirmed live on
2026-12-11 (`tvEmptied=16`).

**VOD ad pipeline (proven).** Ad schedule and decisions run in the downloaded
Ignite JS bundle and the Megablast Rust/WASM ad client, with libcurl statically
inside `libignite.so`. Two insertion paths: cuepoint → `resolveWithAdBreaks`, and
EXPL/SGAI `getVideoAds` → `AdBreakManager` (regolith). The shipped patch is
`libpvhook.so`, a memcpy GOT hook that blanks the regolith `"playlist"` (plus the
truncated/split-chunk handling). The inline `chapteringAdBreak` patch is a second
layer that has never been proven to suppress anything on its own. Self-stamps:
`PVKILL path=tv|tv-trunc|tv-split|tv-split-first|tv-reassembled|movie` and the
`PVOBS` counters. See `docs/PRIME_VIDEO_ATV_SYSTEM_DESIGN.md`.

**Live sports (partial, from the 2026-10-01 NFL session).**
- The side-panel shop and "Bet tracking" overlays are **X-Ray LiveExplore**
  (`liveExploreUpdatesV3` JSON from `amzpvxrayassetv2-a.akamaihd.net` and a
  CloudFront distribution whose ID rotates). They are not the video ad. DNS block
  is brittle (rotation), URL rewrite returns 403, and the memcpy strip is a no-op.
  The durable path is a JS-VM or `HTTP_CreateHandler` hook.
- The live **video ad** is server-stitched (SSAI, one Widevine session across
  content and ad). The `adMetadata` notifications in the X-Ray feed carry the ad
  timeline, but they're **encrypted** (`iv`/`kid`), so there's no plaintext timing
  seam at that layer.
- Still unknown: whether live breaks ever go through regolith/`getVideoAds` (which
  the shipped hook would empty), or whether they're baked into the live segments.
  Tonight's capture answers that.

**Signals expected to mark a break** (all from VOD v16; none yet proven on live):

| Edge | Signal | Notes |
|---|---|---|
| start | `PVKILL ...` / a `PVOBS tvEmptied` increment | Only if live uses the regolith path. Would mean the patch already acts on live. |
| start | ~27× `Successfully uploaded metrics ... region: us-east-1` within ~2 s | VOD ad-start oracle (beacon burst). The analyzer counts ≥8 within 3 s as a burst. |
| start + end | `c2.amlogic.hevc.decoder.secure ... Discard frames from previous generation` + `VideoResolutionChange` + a crop change | Codec boundary between separate encodes. The crop delta is title-specific (960 content vs 1080 ad on one VOD title). |
| either | `MegablastLog` lines naming break, ad, cue or chaptering | WASM log mirror; the wording on live is unknown. |
| overlay | `liveExplore` / X-Ray fetch activity | Not a video-ad marker, but log it so overlay pop-ups can be told apart from breaks. |

**Seam order to judge the result by** (workflow doc §"Try ad-removal approaches"):
(1) an ad-free variant the server already sends (CDN-fallback/clean manifest),
(2) empty the ad schedule (does regolith fire on live?), (3) mark breaks watched,
(4) slate mask, with the trigger taken from the most reliable, earliest signal
above. Because live SSAI puts the ad in the pixels, (4) is the likely floor, as it
was for ESPN and Paramount+ live.
