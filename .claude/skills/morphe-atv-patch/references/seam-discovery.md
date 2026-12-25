# Path B: finding a new seam or patching a new app

## B1. Look for a shipped sibling first

Match the app's package, player and ad SDK names against `docs/SEAM_MAP.md` (Engines) and
`node scripts/seam-map/check.mjs`. Apps on one player or SDK family share seams:

- Fox One is Tubi-class (Fox IMA-DAI SDK).
- RTÉ followed the IMA media3 playbook.
- discovery+ uses the WBD Bolt/Beam player from HBO Max, with unobfuscated names. Its design
  came straight from HBO Max and passed the first device test (PR #336).
- Pluto v17 is a Paramount+ (AVIA) rebuild.

A sibling turns a new app into a port. Read its `Fingerprints.kt` first. For a brand-new app,
follow `docs/PARESH_APK_ANALYSIS_METHODOLOGY.md` (APKiD, split vs universal, decompile, search,
document) and start from the SeamHunter report (SKILL.md Step 0).

## B2. Classify the engine

- **Client ad SDK** (Google IMA / IMA-DAI, FreeWheel): the schedule surfaces as cue points,
  ad-break lists, an `AdsManager` or a `StreamRequest`.
- **Manifest SSAI / SGAI**: ads are in the stream; the client sees manifest markers and ad hosts.
- **Proprietary native / JS pipeline** (Prime Video libignite, Netflix appboot JS in V8, WebView
  players): see `native.md`.

**SSAI reachability decides removability.** If the ad-break timeline is parsed in Java (Pluto
`StitcherSession.getAdBreaks()`), empty it in bytecode. If it lives in a sealed native pipeline,
go to `native.md`; that's not a wall, it's a different toolchain.

## B3. Find delivery before code

- **AdGuard Home query log filtered by the TV's IP** is the highest-value diagnostic; it beats
  logcat for WebView traffic. An AGH filtering-log JSON shows exactly which rule suppresses ads
  (`$jsonprune`, `$replace`, host block), and that often ports straight to a bytecode hook.
- PCAPdroid confirms which host serves the ad.
- Never run AGH and AdGuard (app) at the same time.
- Note load-bearing hosts (e.g. `imasdk.googleapis.com` for Paramount+) before blocking anything.

## B4. Map the four layers

delivery (host / manifest element) → code seam (what the fingerprint matches) → patch evidence
(the log line our code prints when it acts) → device signature (what logcat shows when an ad
really plays). Write all four down before coding; the last two are how you'll prove it works.

**Check the evidence can exist.** AVIA (Paramount+, Pluto v17) logs nothing about ad decisions at
default verbosity, so install-and-compare can't tell two builds apart. If the app is silent, your
own patch-evidence line is the only oracle: design it in.

## B5. Choose the cut point, in this order

Go down only when the higher approach doesn't exist for the app:

1. **Select the ad-free variant the server already sends** (WBD `StreamInfo$Type.FALLBACK` on HBO
   Max and discovery+, a CDN-failover manifest). Removes ads at the source; no timeline repair.
2. **Empty the ad schedule**: cue points → empty `long[]`, insertion points → empty list, an empty
   IMA `StreamRequest`. The player never enters a break, so it's seamless.
3. **Mark breaks as already watched** so the app's own skip logic jumps them (discovery+
   `isAdBreakAlreadyWatched`).
4. **Mask on screen** (slate + mute, `docs/LIVE_SPORTS_AD_SLATE_PLAYBOOK.md`) when ads are in the
   pixels of a live server-stitched stream and nothing upstream is reachable. Or leave it and say
   so in the description.

**Zero the ad data, never the flow the player waits on.** Content start is often gated on an ad
callback: RTÉ v2 and Paramount+ hung on an infinite spinner when `onAdsManagerLoaded` was
neutered. If ads are gone but you see a spinner, black gap, stutter or a caught SDK NPE, you cut
too far downstream: move upstream to the schedule.

**Look for a second route before you stop.** Apps replace ad screens gradually and keep the old code,
so one ad type can have two controllers (Netflix pause ads, #430). List everything that opens the ad
screen or names the ad's type, and check your cut covers each one.

## B6. Ad vs content: find a marker the ad carries

- **Never use DRM (or its absence) as the only discriminator.** ViX 4.52.0 (#316): "clear period
  among protected periods" worked on Widevine titles and failed on an unencrypted series where
  every period is clear. Use the ad's own marker: an `EventStream` (ViX/Lura
  `schemeIdUri="urn:lura:…"` with `ctx=vast`), a tracking/beacon element, an ad-CDN path, a
  SCTE-35/ID3 cue (`docs/SCTE35_AD_SIGNALING_REFERENCE.md`). Keep DRM contrast only as a fallback.
- **No ad request to find? Suspect the manifest.** A seekable ad that's always the same creative
  and ramps quality like content is server-stitched. Dump the manifest (a temporary debug build is
  fine) and design against the real thing. Logcat truncates at ~4000 chars, so long signed URLs
  can't be re-fetched from the PC.

## B7. Region and tier gates

If offers depend on region (a free tier, "browse free", a different catalog), list every input
that could decide them before testing: **IP address, Google Play storefront country (Play
Billing), account country, device locale, and whether the APK is re-signed.** discovery+'s Italian
free tier followed the Play storefront country (`IapManager.onStoreMarketplaceRetrievalCompleted`),
not the IP, so a VPN alone didn't show it (#334, PR #338). Changing any of these is behaviour
beyond ad removal: a separate, opt-in patch.
