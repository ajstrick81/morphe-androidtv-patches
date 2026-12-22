# Retired apps

Apps this repo used to patch and no longer supports. Their code is removed from `main`
and from new releases; it stays in git history for anyone who wants to pick it up.

## 2026-12-22: MLB.tv and Fox One

**Why:** the maintainer no longer has subscriptions to either service, so the patches
can't be tested or kept working. Neither had a confirmed device test of its main ad
path: MLB.tv's live-break stripping was never seen during a game (free-content playback
was confirmed in [#361](https://github.com/ajstrick81/morphe-androidtv-patches/issues/361)),
and Fox One never had a device report.

| App | Package | Last target | Patch name | Last release that shipped it |
|---|---|---|---|---|
| MLB.tv | `com.bamnetworks.mobile.android.gameday.atbat` | `26.8.1.1` | MLB At Bat Android TV | v1.72.3 |
| Fox One | `com.fox.foxone` | `1.9.2` | Skip ads | v1.72.3 |

**Where the code is:** commit `c2c154f` on `main` is the last one that has both. The
files were:

- `patches/src/main/kotlin/ajstrick81/morphe/patches/mlbtv/` and
  `extensions/extension/src/main/java/ajstrick81/morphe/extension/mlbtv/` (overlay
  helper and HLS manifest rewriter), plus the `MLB_TV` entry in
  `patches/.../shared/compat/AppCompatibilities.kt` and two `-keep` rules in
  `extensions/proguard-rules.pro`
- `patches/src/main/kotlin/ajstrick81/morphe/patches/foxone/`

To look at them: `git show c2c154f:<path>`, or `git checkout c2c154f -- <path>` on a
branch of your own.

**Research kept in `main`:** [`docs/LIVE_SPORTS_AD_SLATE_PLAYBOOK.md`](../LIVE_SPORTS_AD_SLATE_PLAYBOOK.md)
(MLB.tv and Fox One as live-sports examples). Fox One shares its ad SDK with Tubi, which
is still supported.

**If you already patched one of them:** your installed app keeps working as it is.
Morphe Manager simply won't offer these patches in releases after v1.72.3.
