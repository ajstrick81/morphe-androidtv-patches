# [1.75.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.74.1...v1.75.0) (2026-12-31)


### Features

* **youtubetv:** use MicroG 8.0 (app.morphe.android.gms) for GmsCore support ([473fc21](https://github.com/ajstrick81/morphe-androidtv-patches/commit/473fc2154637ba12f6f41f32bb7a6de2bccad1cc))

## [1.74.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.74.0...v1.74.1) (2026-12-30)


### Bug Fixes

* **netflix:** stop Netflix closing by itself after the ad edit ([#441](https://github.com/ajstrick81/morphe-androidtv-patches/issues/441)) ([85450a1](https://github.com/ajstrick81/morphe-androidtv-patches/commit/85450a18e0d2ca8001b5d54d97def87a9f16dc4c))

# [1.74.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.73.2...v1.74.0) (2026-12-30)


### Features

* **pluto:** add 17.6.0 as an experimental target for Skip ads (v17) ([#442](https://github.com/ajstrick81/morphe-androidtv-patches/issues/442)) ([18c8042](https://github.com/ajstrick81/morphe-androidtv-patches/commit/18c8042bf0e7826b0998872dcad79214c00d5b3e))
* **tubi:** add 10.49.5000 as an experimental target ([#443](https://github.com/ajstrick81/morphe-androidtv-patches/issues/443)) ([ffe5fe9](https://github.com/ajstrick81/morphe-androidtv-patches/commit/ffe5fe97dd502feb58a2a347d256c8c26c483709))

## [1.73.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.73.1...v1.73.2) (2026-12-28)


### Bug Fixes

* **netflix:** look for the missing pause-ad route during a REARM window too ([#414](https://github.com/ajstrick81/morphe-androidtv-patches/issues/414)) ([#436](https://github.com/ajstrick81/morphe-androidtv-patches/issues/436)) ([c27436a](https://github.com/ajstrick81/morphe-androidtv-patches/commit/c27436af5ea2e2723981023742f936ba31e67a04))

## [1.73.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.73.0...v1.73.1) (2026-12-27)


### Bug Fixes

* **netflix:** keep looking for the second pause-ad route after the first one lands ([#414](https://github.com/ajstrick81/morphe-androidtv-patches/issues/414)) ([#432](https://github.com/ajstrick81/morphe-androidtv-patches/issues/432)) ([74e2832](https://github.com/ajstrick81/morphe-androidtv-patches/commit/74e2832e1cbfbf0d6e2472c1d48ba4d5c9c90389)), closes [#376](https://github.com/ajstrick81/morphe-androidtv-patches/issues/376)

# [1.73.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.72.5...v1.73.0) (2026-12-25)


### Features

* **netflix:** add 13.2.3 as an experimental target and block a second pause-ad route ([#431](https://github.com/ajstrick81/morphe-androidtv-patches/issues/431)) ([aaa1d63](https://github.com/ajstrick81/morphe-androidtv-patches/commit/aaa1d63072cefffad2bec106d91f6fa885da1661)), closes [#423](https://github.com/ajstrick81/morphe-androidtv-patches/issues/423) [#424](https://github.com/ajstrick81/morphe-androidtv-patches/issues/424)

## [1.72.5](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.72.4...v1.72.5) (2026-12-22)


### Bug Fixes

* **netflix:** remove the pause ad on 13.0.1 and re-check when Netflix returns to the top ([#416](https://github.com/ajstrick81/morphe-androidtv-patches/issues/416)) ([5d4340d](https://github.com/ajstrick81/morphe-androidtv-patches/commit/5d4340d472b9ca5072227a7ebcd785a48fa52bd6)), closes [#414](https://github.com/ajstrick81/morphe-androidtv-patches/issues/414) [#376](https://github.com/ajstrick81/morphe-androidtv-patches/issues/376) [#414](https://github.com/ajstrick81/morphe-androidtv-patches/issues/414)

## [1.72.4](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.72.3...v1.72.4) (2026-12-22)


### Bug Fixes

* retire the MLB.tv and Fox One patches ([#421](https://github.com/ajstrick81/morphe-androidtv-patches/issues/421)) ([179ed8c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/179ed8c2fd1dc9cffd17fe92dcc234b4a23b6f33))

## [1.72.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.72.2...v1.72.3) (2026-12-20)


### Bug Fixes

* **netflix:** turn the V3 follow-up off on Amazon ARM32 ([#376](https://github.com/ajstrick81/morphe-androidtv-patches/issues/376)) ([#415](https://github.com/ajstrick81/morphe-androidtv-patches/issues/415)) ([b0df12d](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b0df12de4f1002e2a94f0d0612d2fc9a4d6a7c5d))

## [1.72.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.72.1...v1.72.2) (2026-12-20)


### Bug Fixes

* **netflix:** recognise build 27250 when its versionName is plain "13.2.2" ([#410](https://github.com/ajstrick81/morphe-androidtv-patches/issues/410)) ([3da8c83](https://github.com/ajstrick81/morphe-androidtv-patches/commit/3da8c834eb8f863963263d7332c9edce7f3c066c)), closes [#408](https://github.com/ajstrick81/morphe-androidtv-patches/issues/408)

## [1.72.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.72.0...v1.72.1) (2026-12-20)


### Bug Fixes

* **netflix:** don't scan ART's ashmem Java heap on Fire OS 7 ([#409](https://github.com/ajstrick81/morphe-androidtv-patches/issues/409)) ([4916ad0](https://github.com/ajstrick81/morphe-androidtv-patches/commit/4916ad0a732893942a3c2f6c97a14bd0262357a3)), closes [#376](https://github.com/ajstrick81/morphe-androidtv-patches/issues/376) [#376](https://github.com/ajstrick81/morphe-androidtv-patches/issues/376)

# [1.72.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.71.1...v1.72.0) (2026-12-19)


### Features

* **netflix:** ship opt-in "Suppress Netflix -14 dialog" ([#407](https://github.com/ajstrick81/morphe-androidtv-patches/issues/407)) ([aba8ecd](https://github.com/ajstrick81/morphe-androidtv-patches/commit/aba8ecdf05d482b8bc24c9a26ee47deb9f0c1b51)), closes [#385](https://github.com/ajstrick81/morphe-androidtv-patches/issues/385)

## [1.71.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.71.0...v1.71.1) (2026-12-19)


### Bug Fixes

* **tubi): no hitch at ad cue points; feat(peacock:** 7.11.200 + Layer 8 by field name ([#406](https://github.com/ajstrick81/morphe-androidtv-patches/issues/406)) ([cb6955e](https://github.com/ajstrick81/morphe-androidtv-patches/commit/cb6955e0defb55358b115c8ff68124d124037725)), closes [#405](https://github.com/ajstrick81/morphe-androidtv-patches/issues/405) [#273](https://github.com/ajstrick81/morphe-androidtv-patches/issues/273) [#404](https://github.com/ajstrick81/morphe-androidtv-patches/issues/404)

# [1.71.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.70.0...v1.71.0) (2026-12-19)


### Features

* **netflix:** promote 13.2.2 build 27250 to stable ([#403](https://github.com/ajstrick81/morphe-androidtv-patches/issues/403)) ([816d56c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/816d56c8b5ca59cf254c6fbef382941ed7928c7d))

# [1.70.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.69.1...v1.70.0) (2026-12-16)


### Features

* **mediasetspain:** add the Fire TV build 8.1.20 ([#398](https://github.com/ajstrick81/morphe-androidtv-patches/issues/398)) ([730013c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/730013c8122037d9369c500450c78e300b55dcf3))

## [1.69.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.69.0...v1.69.1) (2026-12-16)


### Bug Fixes

* **mediasetspain:** target Mediaset Infinity España TV 8.1.19 ([#396](https://github.com/ajstrick81/morphe-androidtv-patches/issues/396)) ([e307610](https://github.com/ajstrick81/morphe-androidtv-patches/commit/e3076105aa88ea2f4438ea772b76983327734fda))

# [1.69.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.68.0...v1.69.0) (2026-12-13)


### Features

* **tvunplugged:** live ad-break slate for YouTube TV 3.83.01 ([#395](https://github.com/ajstrick81/morphe-androidtv-patches/issues/395)) ([622b094](https://github.com/ajstrick81/morphe-androidtv-patches/commit/622b09467ef26094c6420361cd3ba84d72f06458))

# [1.68.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.67.0...v1.68.0) (2026-12-13)


### Features

* **mediasetspain:** replace the phone patch with Mediaset Infinity España TV ([#390](https://github.com/ajstrick81/morphe-androidtv-patches/issues/390)) ([#394](https://github.com/ajstrick81/morphe-androidtv-patches/issues/394)) ([034d951](https://github.com/ajstrick81/morphe-androidtv-patches/commit/034d9510fcfa7899cbc3396ffb72372c2dadbd67)), closes [#393](https://github.com/ajstrick81/morphe-androidtv-patches/issues/393)

# [1.67.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.66.1...v1.67.0) (2026-12-13)


### Features

* **mediasetspain:** skip ads in Mediaset Infinity España 7.0.21 ([#390](https://github.com/ajstrick81/morphe-androidtv-patches/issues/390)) ([#393](https://github.com/ajstrick81/morphe-androidtv-patches/issues/393)) ([0b15852](https://github.com/ajstrick81/morphe-androidtv-patches/commit/0b158520909d015b69aad1768a10b4fb91a569b4))

## [1.66.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.66.0...v1.66.1) (2026-12-13)


### Bug Fixes

* **primevideo:** fit the stadium slate to the screen on Android TV WebViews ([#392](https://github.com/ajstrick81/morphe-androidtv-patches/issues/392)) ([efa8907](https://github.com/ajstrick81/morphe-androidtv-patches/commit/efa890759bcf18992d457b86a674fe080dcc6090))

# [1.66.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.65.0...v1.66.0) (2026-12-13)


### Features

* **primevideo:** animated stadium page as the default live slate ([#391](https://github.com/ajstrick81/morphe-androidtv-patches/issues/391)) ([4baa2bf](https://github.com/ajstrick81/morphe-androidtv-patches/commit/4baa2bfe82d8919b19bd210e3c3b72fdaa4bbd76))

# [1.65.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.64.0...v1.65.0) (2026-12-12)


### Features

* **primevideo:** add an opt-in slate that covers live sports commercial breaks ([#389](https://github.com/ajstrick81/morphe-androidtv-patches/issues/389)) ([20741e8](https://github.com/ajstrick81/morphe-androidtv-patches/commit/20741e831a6f54da2864a9662194883e66045ccd)), closes [#381](https://github.com/ajstrick81/morphe-androidtv-patches/issues/381)

# [1.64.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.63.3...v1.64.0) (2026-12-11)


### Features

* **primevideo:** add 6.24.15 and locate the v16 mid-roll kill at runtime ([#386](https://github.com/ajstrick81/morphe-androidtv-patches/issues/386)) ([53d5ecd](https://github.com/ajstrick81/morphe-androidtv-patches/commit/53d5ecd1cf73cc63e93c4193be62f84605326687)), closes [#384](https://github.com/ajstrick81/morphe-androidtv-patches/issues/384)

## [1.63.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.63.2...v1.63.3) (2026-12-10)


### Bug Fixes

* **netflix:** re-apply the ad kill after the TV wakes and catch later copies of the ad code ([#370](https://github.com/ajstrick81/morphe-androidtv-patches/issues/370)) ([#375](https://github.com/ajstrick81/morphe-androidtv-patches/issues/375)) ([5872c2e](https://github.com/ajstrick81/morphe-androidtv-patches/commit/5872c2e0b1801ac16aeb598d506240b92b0b918a)), closes [#369](https://github.com/ajstrick81/morphe-androidtv-patches/issues/369)

## [1.63.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.63.1...v1.63.2) (2026-12-09)


### Bug Fixes

* **youtubetv:** stop the false root-install toast on non-clone installs ([#382](https://github.com/ajstrick81/morphe-androidtv-patches/issues/382)) ([#383](https://github.com/ajstrick81/morphe-androidtv-patches/issues/383)) ([80e68df](https://github.com/ajstrick81/morphe-androidtv-patches/commit/80e68df2be5f4dfd41ae8040cc246dc471782ef4))

## [1.63.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.63.0...v1.63.1) (2026-12-08)


### Bug Fixes

* **pluto:** strip the v17-era ad formats on 5.66 and mute the live player ([#371](https://github.com/ajstrick81/morphe-androidtv-patches/issues/371)) ([#377](https://github.com/ajstrick81/morphe-androidtv-patches/issues/377)) ([7ebcc3e](https://github.com/ajstrick81/morphe-androidtv-patches/commit/7ebcc3e65f887703e0bcaf024c879def41ece18e))

# [1.63.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.62.4...v1.63.0) (2026-12-03)


### Bug Fixes

* **build:** unignore toolkit build script and proof log (gitignore '*.log' and '**/build/' swallowed them — this is why they were missing from the PR) ([129f10e](https://github.com/ajstrick81/morphe-androidtv-patches/commit/129f10ec0efa42e355eb82a5970650b9d14947ad))


### Features

* **youtubetv:** receiver-side TvScripts injection toolkit for LineageOS AndroidMediaShell ([12c0256](https://github.com/ajstrick81/morphe-androidtv-patches/commit/12c0256f3f4e9c9c3d651bf6dd23d5a995ac07e8)), closes [#357](https://github.com/ajstrick81/morphe-androidtv-patches/issues/357)

## [1.62.4](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.62.3...v1.62.4) (2026-12-03)


### Bug Fixes

* **netflix:** Fire OS 7 / ARM32 snapshot scanner, gated to Amazon with direct-scan fallback ([#366](https://github.com/ajstrick81/morphe-androidtv-patches/issues/366)) ([1147650](https://github.com/ajstrick81/morphe-androidtv-patches/commit/114765048d8944f784911e3a303a722ea90ada13)), closes [#340](https://github.com/ajstrick81/morphe-androidtv-patches/issues/340) [#317](https://github.com/ajstrick81/morphe-androidtv-patches/issues/317)

## [1.62.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.62.2...v1.62.3) (2026-12-02)


### Bug Fixes

* **primevideo:** close a truncated mid-roll playlist when its first ad is the cut-off one ([#363](https://github.com/ajstrick81/morphe-androidtv-patches/issues/363)) ([94e9d16](https://github.com/ajstrick81/morphe-androidtv-patches/commit/94e9d16f190b9d7b4ca77ce933898c9ef2f0cd24)), closes [#352](https://github.com/ajstrick81/morphe-androidtv-patches/issues/352) [#260](https://github.com/ajstrick81/morphe-androidtv-patches/issues/260)

## [1.62.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.62.1...v1.62.2) (2026-12-01)


### Bug Fixes

* **mlbtv:** make the manifest rewrite assemble and load on 26.8.1.1 ([#362](https://github.com/ajstrick81/morphe-androidtv-patches/issues/362)) ([0f9746a](https://github.com/ajstrick81/morphe-androidtv-patches/commit/0f9746aa7677aaaed422ed19b70fc7b42d027da7))

## [1.62.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.62.0...v1.62.1) (2026-12-01)


### Bug Fixes

* **bbciplayer:** Use const/16 and point to Morphe Helper for the APK ([#360](https://github.com/ajstrick81/morphe-androidtv-patches/issues/360)) ([061c912](https://github.com/ajstrick81/morphe-androidtv-patches/commit/061c9123be4123c82d283be35c667368191eaec2))

# [1.62.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.61.3...v1.62.0) (2026-11-30)


### Features

* **bbciplayer:** Add BBC iPlayer 1.0.1 for Android TV ([787a74d](https://github.com/ajstrick81/morphe-androidtv-patches/commit/787a74dc8fb5febc25b72c36fdb4b29075ea0376))

## [1.61.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.61.2...v1.61.3) (2026-11-30)


### Bug Fixes

* Declare the Android TV form factor on every app ([f5eb801](https://github.com/ajstrick81/morphe-androidtv-patches/commit/f5eb801c55145facd7a2118d4db9e01300b27d2f)), closes [#353](https://github.com/ajstrick81/morphe-androidtv-patches/issues/353)

## [1.61.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.61.1...v1.61.2) (2026-11-25)


### Bug Fixes

* **pluto:** port semicoloncolonel v17 hook set to keep Continue Watching, target 17.3.0 ([#346](https://github.com/ajstrick81/morphe-androidtv-patches/issues/346)) ([fb3bd2b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/fb3bd2b5294079d4bc0f90a5597fe26dd5dd275e))

## [1.61.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.61.0...v1.61.1) (2026-11-24)


### Bug Fixes

* **hbomax:** keep playback speed working with 5.1 E-AC-3 audio ([#314](https://github.com/ajstrick81/morphe-androidtv-patches/issues/314)) ([9fd920d](https://github.com/ajstrick81/morphe-androidtv-patches/commit/9fd920d66872ced432a31056541ad0aa81e34b68))

# [1.61.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.60.1...v1.61.0) (2026-11-23)


### Features

* **primevideo:** promote 6.24.7 (v16) from experimental to stable ([ad31d59](https://github.com/ajstrick81/morphe-androidtv-patches/commit/ad31d591f8e6570347df53dc34a55972092881b5))

## [1.60.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.60.0...v1.60.1) (2026-11-23)


### Bug Fixes

* **peacock:** drop 7.5.102 and 7.6.100 targets (server force-update) ([02ba941](https://github.com/ajstrick81/morphe-androidtv-patches/commit/02ba941969e062f261df9edee7878e2c4a708c07))

# [1.60.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.59.0...v1.60.0) (2026-11-20)


### Features

* **discoveryplus:** add opt-in Store Country Override for the Italian free tier ([a516c53](https://github.com/ajstrick81/morphe-androidtv-patches/commit/a516c5351295727be4369523b073946c37b74692))

# [1.59.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.58.0...v1.59.0) (2026-11-20)


### Features

* **joyn:** add experimental Joyn Android TV ad patch ([f1f6c29](https://github.com/ajstrick81/morphe-androidtv-patches/commit/f1f6c2942ebf84c4a9ce87f92b3b68bad58dabdd)), closes [#328](https://github.com/ajstrick81/morphe-androidtv-patches/issues/328)

# [1.58.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.57.0...v1.58.0) (2026-11-20)


### Features

* **discoveryplus:** add experimental discovery+ Android TV ad patches ([88b8b3b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/88b8b3b0fbe940d9c62b7667a35c8116db8ce567))

# [1.57.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.56.0...v1.57.0) (2026-11-19)


### Features

* **mediaset:** support Mediaset Infinity 8.1.20 and mark it stable ([#217](https://github.com/ajstrick81/morphe-androidtv-patches/issues/217)) ([91ba4c0](https://github.com/ajstrick81/morphe-androidtv-patches/commit/91ba4c016ec2906c08d9b74e98e041521953beb8))

# [1.56.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.55.0...v1.56.0) (2026-11-19)


### Features

* **mediaset:** skip ads in Mediaset Infinity Android TV 8.1.13 ([#217](https://github.com/ajstrick81/morphe-androidtv-patches/issues/217)) ([a14c667](https://github.com/ajstrick81/morphe-androidtv-patches/commit/a14c667baf7ad110432a8718f1be205f1896c5e5))

# [1.55.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.54.0...v1.55.0) (2026-11-16)


### Features

* **youtubetv:** YouTube for Android TV - skip ads and MicroG support ([965478a](https://github.com/ajstrick81/morphe-androidtv-patches/commit/965478a21f4d792b433e6e0e696161edb8ab98d4))

# [1.54.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.53.0...v1.54.0) (2026-11-13)


### Features

* **paramount:** add experimental 17.3.0 target ([e56d694](https://github.com/ajstrick81/morphe-androidtv-patches/commit/e56d69473ffa98147bd5abd36a2a93da64d8cca4))

# [1.53.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.52.1...v1.53.0) (2026-11-11)


### Features

* **netflix:** add opt-in legacy engine for TVs that crash at launch ([#317](https://github.com/ajstrick81/morphe-androidtv-patches/issues/317)) ([2bdc276](https://github.com/ajstrick81/morphe-androidtv-patches/commit/2bdc276f0fd63a5548a45e68b21abb70a3b282c3)), closes [#241](https://github.com/ajstrick81/morphe-androidtv-patches/issues/241)

## [1.52.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.52.0...v1.52.1) (2026-11-10)


### Bug Fixes

* **pluto:** strip v17 channel bumpers and reordered creative paths ([#298](https://github.com/ajstrick81/morphe-androidtv-patches/issues/298)) ([77ad227](https://github.com/ajstrick81/morphe-androidtv-patches/commit/77ad2270584a5961b621d017269bbaf19173ba22)), closes [#144](https://github.com/ajstrick81/morphe-androidtv-patches/issues/144)

# [1.52.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.51.0...v1.52.0) (2026-11-10)


### Features

* **vix:** support 4.52.0_tv and remove server-stitched pre-roll ads ([6826310](https://github.com/ajstrick81/morphe-androidtv-patches/commit/6826310fbc924c9597b363b686df4e361d8f97c0)), closes [#315](https://github.com/ajstrick81/morphe-androidtv-patches/issues/315) [#315](https://github.com/ajstrick81/morphe-androidtv-patches/issues/315)

# [1.51.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.50.3...v1.51.0) (2026-11-08)


### Features

* **primevideo:** build the ad-strip hook for arm64-v8a as well as armeabi-v7a ([fd7603b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/fd7603be1e6653546fa1c56451c063778d91206b)), closes [#error](https://github.com/ajstrick81/morphe-androidtv-patches/issues/error) [260/#282](https://github.com/ajstrick81/morphe-androidtv-patches/issues/282)
* **primevideo:** ship the v16 chapteringAdBreak inline patch (rescued from a stash) ([d4d6196](https://github.com/ajstrick81/morphe-androidtv-patches/commit/d4d6196fbccade07dc9a7e171c1d9512fe8de7a9)), closes [#310](https://github.com/ajstrick81/morphe-androidtv-patches/issues/310)
* **primevideo:** support 6.24.7 / 6.24.13 (v16) as experimental targets ([2212d68](https://github.com/ajstrick81/morphe-androidtv-patches/commit/2212d68868ed8c1bbc93f2e5e73387909b7287f4))

## [1.50.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.50.2...v1.50.3) (2026-11-07)


### Bug Fixes

* **primevideo:** close truncated regolith playlist in front of the tail object ([#260](https://github.com/ajstrick81/morphe-androidtv-patches/issues/260)) ([a531e13](https://github.com/ajstrick81/morphe-androidtv-patches/commit/a531e13ab63179d30572a99094c306d818a2da02)), closes [#263](https://github.com/ajstrick81/morphe-androidtv-patches/issues/263)
* **primevideo:** empty a truncated regolith playlist across contiguous chunks ([#260](https://github.com/ajstrick81/morphe-androidtv-patches/issues/260)) ([6fcdd7b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/6fcdd7b1afee7da09714371e132f7532465f4bf9))
* **primevideo:** ship split-tail native hook in bundled resource .so ([#260](https://github.com/ajstrick81/morphe-androidtv-patches/issues/260)) ([83c8c85](https://github.com/ajstrick81/morphe-androidtv-patches/commit/83c8c850f5376b98b24bf09cae5bc9a79f02d6b4)), closes [#120-era](https://github.com/ajstrick81/morphe-androidtv-patches/issues/120-era)

## [1.50.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.50.1...v1.50.2) (2026-11-07)


### Bug Fixes

* **pluto:** correct the v17 seekbar timeline by emptying stale ad-break metadata ([#308](https://github.com/ajstrick81/morphe-androidtv-patches/issues/308)) ([8a8047b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/8a8047b977374369957ba072e6e721af1c86fb3b)), closes [#300](https://github.com/ajstrick81/morphe-androidtv-patches/issues/300) [#298](https://github.com/ajstrick81/morphe-androidtv-patches/issues/298) [#300](https://github.com/ajstrick81/morphe-androidtv-patches/issues/300)

## [1.50.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.50.0...v1.50.1) (2026-11-07)


### Bug Fixes

* **pluto:** no-op the live-slate patch on v17 instead of aborting the run ([#307](https://github.com/ajstrick81/morphe-androidtv-patches/issues/307)) ([48ebd82](https://github.com/ajstrick81/morphe-androidtv-patches/commit/48ebd82dd7cfbeb005d8389e1a79a8f1228b1bdc)), closes [#298](https://github.com/ajstrick81/morphe-androidtv-patches/issues/298)

# [1.50.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.49.0...v1.50.0) (2026-11-07)


### Bug Fixes

* **disney:** drop Disney+ targets cut off by server-side version enforcement ([195a904](https://github.com/ajstrick81/morphe-androidtv-patches/commit/195a904eb0711c1283ce428878ed252106a42131)), closes [#302](https://github.com/ajstrick81/morphe-androidtv-patches/issues/302)
* **disney:** scope Suppress Household Prompt to the build it is pinned to ([#289](https://github.com/ajstrick81/morphe-androidtv-patches/issues/289)) ([17dad4c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/17dad4c77b095946441ed1596bd003020d3bcfe0))


### Features

* **disney:** add experimental Disney+ 26.20.0+rc3-2026.11.02 target ([753fa9d](https://github.com/ajstrick81/morphe-androidtv-patches/commit/753fa9dfce86d0d8c04cc2d335dea102b93d690a)), closes [#167](https://github.com/ajstrick81/morphe-androidtv-patches/issues/167)
* **disney:** support Disney+ 26.20.0+rc3-2026.11.02 ([770bb00](https://github.com/ajstrick81/morphe-androidtv-patches/commit/770bb00847048291d7eaca5b3a35e8b28310bd7f)), closes [#167](https://github.com/ajstrick81/morphe-androidtv-patches/issues/167)

# [1.49.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.48.2...v1.49.0) (2026-11-07)


### Features

* **hbomax:** add experimental 7.14.0.69 target ([#288](https://github.com/ajstrick81/morphe-androidtv-patches/issues/288)) ([9ca4665](https://github.com/ajstrick81/morphe-androidtv-patches/commit/9ca4665a4639924ddc8c705bbf222db0167527c5))

## [1.48.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.48.1...v1.48.2) (2026-11-02)


### Bug Fixes

* **pluto:** disambiguate v17 Skip ads patch name ([#279](https://github.com/ajstrick81/morphe-androidtv-patches/issues/279)) ([#281](https://github.com/ajstrick81/morphe-androidtv-patches/issues/281)) ([7899ed4](https://github.com/ajstrick81/morphe-androidtv-patches/commit/7899ed455cc1c9e5bbe1813da0cf142a46e59763))

## [1.48.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.48.0...v1.48.1) (2026-11-02)


### Bug Fixes

* **pluto:** hide v17 pause ads and stop impression beacons for stripped breaks ([#294](https://github.com/ajstrick81/morphe-androidtv-patches/issues/294)) ([4c07b1c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/4c07b1ca27b7b231d9a83d39c5b843235e8d7d74)), closes [#284](https://github.com/ajstrick81/morphe-androidtv-patches/issues/284)

# [1.48.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.47.0...v1.48.0) (2026-10-31)


### Features

* **netflix:** support 13.2.2 (27250) for household suppression ([#283](https://github.com/ajstrick81/morphe-androidtv-patches/issues/283)) ([220c1f7](https://github.com/ajstrick81/morphe-androidtv-patches/commit/220c1f71bb1ce44bd628e092d803bc3885ee4f6a)), closes [#237](https://github.com/ajstrick81/morphe-androidtv-patches/issues/237)

# [1.47.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.46.2...v1.47.0) (2026-10-31)


### Features

* **hbomax:** remove ad periods, keep 5.1 audio ([#285](https://github.com/ajstrick81/morphe-androidtv-patches/issues/285)) ([d887b59](https://github.com/ajstrick81/morphe-androidtv-patches/commit/d887b59a31c3bb865d3b0ae3ae3a5edba070474f))

## [1.46.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.46.1...v1.46.2) (2026-10-30)


### Bug Fixes

* **disney:** re-pin out-of-household fingerprint for 26.16.0 ([#278](https://github.com/ajstrick81/morphe-androidtv-patches/issues/278)) ([7027d0c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/7027d0c974fad91c4c3c00d09e4de76696392554)), closes [#119](https://github.com/ajstrick81/morphe-androidtv-patches/issues/119)

## [1.46.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.46.0...v1.46.1) (2026-10-29)


### Bug Fixes

* **hbomax:** playback speed chip remote control + auto-hide ([#258](https://github.com/ajstrick81/morphe-androidtv-patches/issues/258)) ([#277](https://github.com/ajstrick81/morphe-androidtv-patches/issues/277)) ([cf49000](https://github.com/ajstrick81/morphe-androidtv-patches/commit/cf490003b918101dcba33a9dc65cd131652ad20d))

# [1.46.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.45.0...v1.46.0) (2026-10-29)


### Bug Fixes

* **pluto:** add v17 VOD Skip ads (AVIA stack) + strip click-tracked ad clips ([#251](https://github.com/ajstrick81/morphe-androidtv-patches/issues/251)) ([8a37071](https://github.com/ajstrick81/morphe-androidtv-patches/commit/8a370719230c32fe4c824080e848c4db947b79ae))


### Features

* **hbomax:** add opt-in playback-speed control ([#258](https://github.com/ajstrick81/morphe-androidtv-patches/issues/258)) ([8b48916](https://github.com/ajstrick81/morphe-androidtv-patches/commit/8b489160493e38725277fc43b8e10adcb0e97024))
* **xumo:** add Skip ads for Xumo Play Android TV ([#247](https://github.com/ajstrick81/morphe-androidtv-patches/issues/247)) ([115d5cf](https://github.com/ajstrick81/morphe-androidtv-patches/commit/115d5cf65f098085882a9bf9d29fabaf98484c4b))

# [1.45.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.44.0...v1.45.0) (2026-10-28)


### Features

* **twitch:** add playback speed controls ([6a49d68](https://github.com/ajstrick81/morphe-androidtv-patches/commit/6a49d68f5ee8040e7b8c2bd59801feb36818370f))

# [1.44.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.43.0...v1.44.0) (2026-10-26)


### Features

* **fawesome:** disable the "New version Available" update prompt (19.7) ([64ffa83](https://github.com/ajstrick81/morphe-androidtv-patches/commit/64ffa830292cf75ce38e055e9430531d5c9a67f7)), closes [#257](https://github.com/ajstrick81/morphe-androidtv-patches/issues/257) [#257](https://github.com/ajstrick81/morphe-androidtv-patches/issues/257)
* **fawesome:** extend update-prompt disable to 20.1 (R8-obfuscated rewrite) ([57ebd6a](https://github.com/ajstrick81/morphe-androidtv-patches/commit/57ebd6a8815eaa49165808c968467133d370c797)), closes [#257](https://github.com/ajstrick81/morphe-androidtv-patches/issues/257)

# [1.43.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.42.3...v1.43.0) (2026-10-25)


### Features

* **netflix:** support 13.2.1 build 27207 (experimental) ([676e203](https://github.com/ajstrick81/morphe-androidtv-patches/commit/676e20399bea8f240113c075269a654820c42533)), closes [212/#232](https://github.com/ajstrick81/morphe-androidtv-patches/issues/232)

## [1.42.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.42.2...v1.42.3) (2026-10-23)


### Bug Fixes

* **tubi:** re-anchor Skip ads for 10.40.5000 + block new image pause-ad surface ([68a0747](https://github.com/ajstrick81/morphe-androidtv-patches/commit/68a07473273b4c29ac23db207dbdb27c296bf78e))

## [1.42.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.42.1...v1.42.2) (2026-10-17)


### Bug Fixes

* **netflix:** re-anchor MASTER ad-kill for re-minified getAdMetadata on 13.0.1-25028 ([#232](https://github.com/ajstrick81/morphe-androidtv-patches/issues/232), [#212](https://github.com/ajstrick81/morphe-androidtv-patches/issues/212)) ([bd621ab](https://github.com/ajstrick81/morphe-androidtv-patches/commit/bd621abf4bcfdaf638eea66b34440c3c1300be0a))

## [1.42.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.42.0...v1.42.1) (2026-10-17)


### Bug Fixes

* **netflix:** bound killads scan budget and filter device-backed memory ([#232](https://github.com/ajstrick81/morphe-androidtv-patches/issues/232)) ([c267a73](https://github.com/ajstrick81/morphe-androidtv-patches/commit/c267a73bbc0001de9566397e6ca1452f11ed69ea))

# [1.42.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.41.0...v1.42.0) (2026-10-17)


### Features

* **future:** add Skip ads patch for Fawesome Movies & TV (Android TV) ([aa21dce](https://github.com/ajstrick81/morphe-androidtv-patches/commit/aa21dcee309bc7132d4144bac7a61c7fc7c042dd)), closes [#233](https://github.com/ajstrick81/morphe-androidtv-patches/issues/233)

# [1.41.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.40.6...v1.41.0) (2026-10-16)


### Features

* **f1tv:** add Unlock UHD (4K) patch ([#245](https://github.com/ajstrick81/morphe-androidtv-patches/issues/245)) ([3d78305](https://github.com/ajstrick81/morphe-androidtv-patches/commit/3d78305dc818ee41c46d27c96c67ef3a1feb5c95)), closes [#243](https://github.com/ajstrick81/morphe-androidtv-patches/issues/243)

## [1.40.6](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.40.5...v1.40.6) (2026-10-15)


### Bug Fixes

* **vix:** restore ad suppression on 4.51.0 by emptying the Lura break schedule ([3692391](https://github.com/ajstrick81/morphe-androidtv-patches/commit/36923917e245dbfc3e920ff70fd4ecdf83606e6f))

## [1.40.5](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.40.4...v1.40.5) (2026-10-06)


### Bug Fixes

* **peacock:** unblock sas sign-in endpoints so fresh device sign-in works ([#230](https://github.com/ajstrick81/morphe-androidtv-patches/issues/230)) ([b425a65](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b425a6536feaab76a3143776c40569c4763a8957)), closes [228/#231](https://github.com/ajstrick81/morphe-androidtv-patches/issues/231)

## [1.40.4](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.40.3...v1.40.4) (2026-10-04)


### Bug Fixes

* **peacock:** preserve shared OkHttp client config so sign-in works ([#230](https://github.com/ajstrick81/morphe-androidtv-patches/issues/230)) ([2fd8350](https://github.com/ajstrick81/morphe-androidtv-patches/commit/2fd835071ef0cc0369e17b864f99ef1f7357f43f)), closes [#228](https://github.com/ajstrick81/morphe-androidtv-patches/issues/228)

## [1.40.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.40.2...v1.40.3) (2026-09-30)


### Bug Fixes

* **peacock:** support 7.10.102 — re-anchor the OkHttp client hook on the builder ([04dca6c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/04dca6c5e2bed02bc3ee396d190c0df2a824e4d1))

## [1.40.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.40.1...v1.40.2) (2026-09-29)


### Bug Fixes

* **tubi:** re-pin Skip ads for Tubi 10.36.5000 ([c755aae](https://github.com/ajstrick81/morphe-androidtv-patches/commit/c755aaefff64f884baed378ab1060a549f0ee6a8))

## [1.40.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.40.0...v1.40.1) (2026-09-28)


### Bug Fixes

* **netflix:** recover MASTER on renamed getAds builds (M1-only) — closes [#212](https://github.com/ajstrick81/morphe-androidtv-patches/issues/212) ([#223](https://github.com/ajstrick81/morphe-androidtv-patches/issues/223)) ([4f1db60](https://github.com/ajstrick81/morphe-androidtv-patches/commit/4f1db60adc663cb25c9b7a6dcf3611a963e0f20f))

# [1.40.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.39.0...v1.40.0) (2026-09-28)


### Features

* **espn:** rotating live scoreboard card for ad-break slate ([#221](https://github.com/ajstrick81/morphe-androidtv-patches/issues/221)) ([c7b1dff](https://github.com/ajstrick81/morphe-androidtv-patches/commit/c7b1dffde5c606849577652771a3711c26152b42))

# [1.39.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.38.0...v1.39.0) (2026-09-27)


### Features

* **raiplay:** add Skip ads patch for RaiPlay Android TV ([#217](https://github.com/ajstrick81/morphe-androidtv-patches/issues/217)) ([d19408b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/d19408bd552f60e246f502c9b73a5c639d1bdc3e))

# [1.38.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.37.7...v1.38.0) (2026-09-26)


### Bug Fixes

* **privacy:** make unneeded TLS trust overrides opt-in ([81ab2fc](https://github.com/ajstrick81/morphe-androidtv-patches/commit/81ab2fc04d529294757da5802026610201547c61))
* **tubi:** make WebView hooks label-free so Skip ads and Block analytics can stack ([ecd9f58](https://github.com/ajstrick81/morphe-androidtv-patches/commit/ecd9f58f7282739081926b4630e75806958860c0))


### Features

* **tubi:** add opt-in "Block analytics & tracking" patch ([b8d0fef](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b8d0feff0a5c59ed50ab7bc0585ceaa57cba2b85))

## [1.37.7](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.37.6...v1.37.7) (2026-09-26)


### Bug Fixes

* **netflix:** suppress household prompt on both profile-select and playback routes ([45609ef](https://github.com/ajstrick81/morphe-androidtv-patches/commit/45609ef40ca5fecb812f99ef65d5fa4738d60c0a)), refs [#168](https://github.com/ajstrick81/morphe-androidtv-patches/issues/168) (scan-based fix; the #168 load-hook is still open)

## [1.37.6](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.37.5...v1.37.6) (2026-09-25)


### Bug Fixes

* fail clearly when Morphe Manager stripped the armeabi-v7a libraries ([26d8e2a](https://github.com/ajstrick81/morphe-androidtv-patches/commit/26d8e2aa06a26804530db2eaf4d030d23ea6f388))

## [1.37.5](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.37.4...v1.37.5) (2026-09-24)


### Bug Fixes

* **pluto:** lift the live ad mask when the last ad ends ([cce4172](https://github.com/ajstrick81/morphe-androidtv-patches/commit/cce417218d339446aab80a1bf476ff9f66647aed))

## [1.37.4](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.37.3...v1.37.4) (2026-09-20)


### Bug Fixes

* **primevideo:** blank complete ad items in truncated mid-roll chunks ([#120](https://github.com/ajstrick81/morphe-androidtv-patches/issues/120)) ([5828353](https://github.com/ajstrick81/morphe-androidtv-patches/commit/5828353e07cab6e0eda673da9404e54fd50c48ff))

## [1.37.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.37.2...v1.37.3) (2026-09-19)


### Bug Fixes

* **espn:** match live break slate to the exact game via ProgramData.eventId ([ec91b80](https://github.com/ajstrick81/morphe-androidtv-patches/commit/ec91b8012759972cec2dcec2e47b5c0b60688373))

## [1.37.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.37.1...v1.37.2) (2026-09-16)


### Bug Fixes

* **primevideo:** salvage media.urls from truncated regolith pre-roll ([eb49a0c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/eb49a0c4cf868774dea907875960753ecd38e8a9)), closes [#14](https://github.com/ajstrick81/morphe-androidtv-patches/issues/14)

## [1.37.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.37.0...v1.37.1) (2026-09-15)


### Bug Fixes

* **netflix:** tighten ADVw fingerprint + add ANCHOR MAP self-detection ([#166](https://github.com/ajstrick81/morphe-androidtv-patches/issues/166)) ([fe11328](https://github.com/ajstrick81/morphe-androidtv-patches/commit/fe1132884538f700cb5b5d67c9541ad48f64462f))

# [1.37.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.36.0...v1.37.0) (2026-09-15)


### Features

* **rte:** add RTÉ Player Android TV ad suppression (client VOD IMA) ([d17127a](https://github.com/ajstrick81/morphe-androidtv-patches/commit/d17127ae05b4e577962a0ed5043e285f0a5d0ba9))
* **rte:** seamless VOD ad suppression — empty the ad-break schedule (#RTE) ([e86b113](https://github.com/ajstrick81/morphe-androidtv-patches/commit/e86b113d9b0bfd675565db88eaf0b10359821a07)), closes [#RTE](https://github.com/ajstrick81/morphe-androidtv-patches/issues/RTE)

# [1.36.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.35.3...v1.36.0) (2026-09-14)


### Features

* **netflix:** atomic wildcard MASTER fallback + drift self-detection ([#166](https://github.com/ajstrick81/morphe-androidtv-patches/issues/166)) ([e2382b4](https://github.com/ajstrick81/morphe-androidtv-patches/commit/e2382b4c86004235beb8f098ce987d542da84004))
* **netflix:** wildcard ADV fallback to close getAdMetadata middle branch ([#166](https://github.com/ajstrick81/morphe-androidtv-patches/issues/166)) ([cc6d974](https://github.com/ajstrick81/morphe-androidtv-patches/commit/cc6d9740c954a90c1d795125a1b2f0b1ddc5dd0f))

## [1.35.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.35.2...v1.35.3) (2026-09-14)


### Bug Fixes

* **primevideo:** don't abort patching on v16 (6.24.x) — optional ad hooks ([#120](https://github.com/ajstrick81/morphe-androidtv-patches/issues/120)) ([d697b24](https://github.com/ajstrick81/morphe-androidtv-patches/commit/d697b2405be027b895efbe0d935fb4f2f12df52f))

## [1.35.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.35.1...v1.35.2) (2026-09-13)


### Bug Fixes

* **disney:** support v26.16.0 — make pause-ad seam optional ([#167](https://github.com/ajstrick81/morphe-androidtv-patches/issues/167)) ([3ae1c2a](https://github.com/ajstrick81/morphe-androidtv-patches/commit/3ae1c2a8166d7fbc2222c07c72f607ba81032fbe))

## [1.35.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.35.0...v1.35.1) (2026-09-09)


### Bug Fixes

* **pluto:** mute live ad breaks at stream level so audio can't survive the mask ([#152](https://github.com/ajstrick81/morphe-androidtv-patches/issues/152)) ([4a904fc](https://github.com/ajstrick81/morphe-androidtv-patches/commit/4a904fc6dda49d26438f6fe792294a3bd5b16798))

# [1.35.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.34.1...v1.35.0) (2026-09-08)


### Features

* **pluto:** mask live commercial breaks with black screen + mute ([#152](https://github.com/ajstrick81/morphe-androidtv-patches/issues/152)) ([d4c122c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/d4c122cd8c2946cdf749415961b97da41262f40c))

## [1.34.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.34.0...v1.34.1) (2026-09-07)


### Bug Fixes

* **pluto:** re-map resume bookmark into ad-stripped timeline ([#147](https://github.com/ajstrick81/morphe-androidtv-patches/issues/147)) ([65efe05](https://github.com/ajstrick81/morphe-androidtv-patches/commit/65efe05b1b2dc04265e46d1737287b6a3afe4d6c)), closes [#2](https://github.com/ajstrick81/morphe-androidtv-patches/issues/2)

# [1.34.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.33.1...v1.34.0) (2026-09-07)


### Features

* **espn:** Clone + Disable auto-updates patches, and make the live slate optional ([#158](https://github.com/ajstrick81/morphe-androidtv-patches/issues/158)) ([2376924](https://github.com/ajstrick81/morphe-androidtv-patches/commit/237692495ea6fec17efb4ec81c26459ba44297f7))

## [1.33.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.33.0...v1.33.1) (2026-09-07)


### Bug Fixes

* **espn:** simplify slate picker (Video / Video+Score / Overlay / Blank) ([#157](https://github.com/ajstrick81/morphe-androidtv-patches/issues/157)) ([ea19d5c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/ea19d5c0f4ae88e2cbe41b3dbf5175dc03ffcdea))

# [1.33.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.32.0...v1.33.0) (2026-09-07)


### Features

* **espn:** animated Be Right Back overlay slate, live-score strip fixes & slate picker ([#156](https://github.com/ajstrick81/morphe-androidtv-patches/issues/156)) ([d085d7b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/d085d7b08c04cf3b2decbee6391bef53795496cf)), closes [hi#performance](https://github.com/hi/issues/performance)

# [1.32.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.31.0...v1.32.0) (2026-09-06)


### Features

* **peacock:** support v7.8.100 ([#153](https://github.com/ajstrick81/morphe-androidtv-patches/issues/153)) ([6c4224b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/6c4224b433d0826d5fda9d47f415681107b63cd9))

# [1.31.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.30.4...v1.31.0) (2026-09-05)


### Features

* **espn:** mask live commercial breaks with a slate + mute; suppress VOD ads ([#150](https://github.com/ajstrick81/morphe-androidtv-patches/issues/150)) ([670afa2](https://github.com/ajstrick81/morphe-androidtv-patches/commit/670afa2ae98745d38653d05b190a76e0df44f45d))

## [1.30.4](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.30.3...v1.30.4) (2026-09-04)


### Bug Fixes

* **pluto:** detect VOD ads positively so un-DRM'd-content titles don't break ([870e4f1](https://github.com/ajstrick81/morphe-androidtv-patches/commit/870e4f19892aff5f393f01bb6faa2777f8cf7149)), closes [#144](https://github.com/ajstrick81/morphe-androidtv-patches/issues/144)

## [1.30.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.30.2...v1.30.3) (2026-08-29)


### Bug Fixes

* **paramount:** harden ad-patch fingerprints; verify + support v16.19.0 ([#142](https://github.com/ajstrick81/morphe-androidtv-patches/issues/142)) ([5fcbb59](https://github.com/ajstrick81/morphe-androidtv-patches/commit/5fcbb596f55702f180223857b4dcec06a541b89b))

## [1.30.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.30.1...v1.30.2) (2026-08-29)


### Bug Fixes

* **paramount:** revert live-slate PTS-align off the player hot path ([#91](https://github.com/ajstrick81/morphe-androidtv-patches/issues/91)) ([#141](https://github.com/ajstrick81/morphe-androidtv-patches/issues/141)) ([b58e5d2](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b58e5d2a8e096da2765a210b48ccb34fba2edc7c))

## [1.30.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.30.0...v1.30.1) (2026-08-28)


### Bug Fixes

* **paramount:** PTS-align live sports slate for smooth playback ([#91](https://github.com/ajstrick81/morphe-androidtv-patches/issues/91)) ([#139](https://github.com/ajstrick81/morphe-androidtv-patches/issues/139)) ([2b336c0](https://github.com/ajstrick81/morphe-androidtv-patches/commit/2b336c05a39cab0537b0e211697b21e8e556e8cb))

# [1.30.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.29.4...v1.30.0) (2026-08-27)


### Features

* **hbomax:** prefer HBO's ad-free FALLBACK stream (clean SSAI fix, [#125](https://github.com/ajstrick81/morphe-androidtv-patches/issues/125)) ([#137](https://github.com/ajstrick81/morphe-androidtv-patches/issues/137)) ([70b6dd4](https://github.com/ajstrick81/morphe-androidtv-patches/commit/70b6dd40872f2835ec5b40809bed2180fae714e4))

## [1.29.4](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.29.3...v1.29.4) (2026-08-26)


### Bug Fixes

* **hbomax:** revert Block SSAI Ad Origins to opt-in (resume 39999 regression) ([#135](https://github.com/ajstrick81/morphe-androidtv-patches/issues/135)) ([9ad3118](https://github.com/ajstrick81/morphe-androidtv-patches/commit/9ad31181948e33a8a9e3f0ef090b86273c554b36)), closes [#134](https://github.com/ajstrick81/morphe-androidtv-patches/issues/134) [#125](https://github.com/ajstrick81/morphe-androidtv-patches/issues/125)

## [1.29.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.29.2...v1.29.3) (2026-08-25)


### Bug Fixes

* **hbomax:** enable Block SSAI Ad Origins by default ([#134](https://github.com/ajstrick81/morphe-androidtv-patches/issues/134)) ([df5a33a](https://github.com/ajstrick81/morphe-androidtv-patches/commit/df5a33ac50824010f3264f6cfb4d3e0d31b4a875)), closes [#125](https://github.com/ajstrick81/morphe-androidtv-patches/issues/125) [#125](https://github.com/ajstrick81/morphe-androidtv-patches/issues/125)

## [1.29.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.29.1...v1.29.2) (2026-08-23)


### Bug Fixes

* **paramount:** self-correct live slate segment duration to smooth breaks ([3f5a6cd](https://github.com/ajstrick81/morphe-androidtv-patches/commit/3f5a6cd822241770c256262503f5dadfeb4e566c))

## [1.29.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.29.0...v1.29.1) (2026-08-23)


### Bug Fixes

* **twitch:** drop phone Skip ads patch so ATV patching no longer aborts ([#126](https://github.com/ajstrick81/morphe-androidtv-patches/issues/126)) ([0f20370](https://github.com/ajstrick81/morphe-androidtv-patches/commit/0f203704002a9b576a859fbe1a7d18b2a60c403b)), closes [#128](https://github.com/ajstrick81/morphe-androidtv-patches/issues/128)

# [1.29.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.28.0...v1.29.0) (2026-08-18)


### Features

* **hbomax:** 7.9.0.61 support + opt-in in-app SSAI ad-origin block ([80fbf0b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/80fbf0b1a657264fca2971b96f9bc7032085ec7d)), closes [#118](https://github.com/ajstrick81/morphe-androidtv-patches/issues/118)

# [1.28.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.27.0...v1.28.0) (2026-08-17)


### Features

* **disney:** opt-in Suppress Household Prompt patch ([3abbba5](https://github.com/ajstrick81/morphe-androidtv-patches/commit/3abbba57422a196612d14418992102c52b143f85))

# [1.27.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.26.3...v1.27.0) (2026-08-16)


### Features

* **paramount:** replace live sports commercial breaks with slate ([#91](https://github.com/ajstrick81/morphe-androidtv-patches/issues/91)) ([#114](https://github.com/ajstrick81/morphe-androidtv-patches/issues/114)) ([40b28ec](https://github.com/ajstrick81/morphe-androidtv-patches/commit/40b28ec23319aa612bcc878c02147b5084bfb471))

## [1.26.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.26.2...v1.26.3) (2026-08-14)


### Bug Fixes

* **primevideo:** stop native ad-strip causing the mid-roll/resume restart ([#14](https://github.com/ajstrick81/morphe-androidtv-patches/issues/14)) ([0e7a4fe](https://github.com/ajstrick81/morphe-androidtv-patches/commit/0e7a4fe5922065244f932665d15dadd96175d880))

## [1.26.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.26.1...v1.26.2) (2026-08-14)


### Bug Fixes

* **twitchatv:** strip client-side ad-pod tags so the "Ad 1 of 3" break is gone ([9e77b17](https://github.com/ajstrick81/morphe-androidtv-patches/commit/9e77b17898766c0693aa8cc4ba926718211942e6)), closes [#EXT-X-DATERANGE](https://github.com/ajstrick81/morphe-androidtv-patches/issues/EXT-X-DATERANGE) [#EXT-X-DATERANGE](https://github.com/ajstrick81/morphe-androidtv-patches/issues/EXT-X-DATERANGE) [#75](https://github.com/ajstrick81/morphe-androidtv-patches/issues/75)

## [1.26.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.26.0...v1.26.1) (2026-08-14)


### Bug Fixes

* **netflix:** re-anchor legacy ad-strip to _syncAdsLength (metadata.ads path) ([#105](https://github.com/ajstrick81/morphe-androidtv-patches/issues/105)) ([0bb8497](https://github.com/ajstrick81/morphe-androidtv-patches/commit/0bb84973dbd4813de0f81a80c40c9e11cd49eb9b))

# [1.26.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.25.0...v1.26.0) (2026-08-14)


### Features

* **netflix:** rebuild ad-strip for dynamic ad insertion + household prompt ([#103](https://github.com/ajstrick81/morphe-androidtv-patches/issues/103)) ([2b8f2db](https://github.com/ajstrick81/morphe-androidtv-patches/commit/2b8f2dbdfe7e29e7354300378e9e5893d4cbfd95))

# [1.25.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.24.0...v1.25.0) (2026-08-12)


### Features

* **twitch-atv:** block ads on the Twitch Android-TV app (Starshot WebView) ([#101](https://github.com/ajstrick81/morphe-androidtv-patches/issues/101)) ([4ff8030](https://github.com/ajstrick81/morphe-androidtv-patches/commit/4ff80309a60d5513545301b96c888b4fce9cb725)), closes [#EXT-X-DISCONTINUITY](https://github.com/ajstrick81/morphe-androidtv-patches/issues/EXT-X-DISCONTINUITY) [#EXTINF](https://github.com/ajstrick81/morphe-androidtv-patches/issues/EXTINF) [#EXT-X-DISCONTINUITY](https://github.com/ajstrick81/morphe-androidtv-patches/issues/EXT-X-DISCONTINUITY)

# [1.24.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.23.0...v1.24.0) (2026-08-09)


### Features

* **testing:** autotest profile for Prime Video .mod clone ([#98](https://github.com/ajstrick81/morphe-androidtv-patches/issues/98)) ([f73d6d1](https://github.com/ajstrick81/morphe-androidtv-patches/commit/f73d6d1d3a2dc1cc17658d98b649d2b5dc133e86))

# [1.23.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.22.0...v1.23.0) (2026-08-09)


### Features

* **netflix:** opt-in "Suppress Household Prompt" patch ([b99726f](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b99726f37054970ac9071b2fbdb5e4ea2d6612bf))

# [1.22.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.21.1...v1.22.0) (2026-08-09)


### Bug Fixes

* **testing:** TV LEANBACK launch + ATTACH mode for apps without blind-resume ([925745e](https://github.com/ajstrick81/morphe-androidtv-patches/commit/925745ef067c315d1bd10e49b25d0b72ba61a925))


### Features

* **primevideo:** libpvhook self-stamp marker for autonomous testing ([776a566](https://github.com/ajstrick81/morphe-androidtv-patches/commit/776a5660bf12e55bf0f7871366a89538190eb785))
* **testing:** generalized profile-driven autonomous app tester ([2112f81](https://github.com/ajstrick81/morphe-androidtv-patches/commit/2112f8135d336744c50a706c12c2389829a91430))
* **testing:** state-probe mode + document PV MediaSession opacity ([2e96e83](https://github.com/ajstrick81/morphe-androidtv-patches/commit/2e96e83361c44af1ad57cb59a4bd0e9f52d28615))

## [1.21.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.21.0...v1.21.1) (2026-08-08)


### Bug Fixes

* **netflix:** ship the frida-gadget binary in the patch bundle ([b8e456d](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b8e456d6659451cb64df655f76e5ef6985b92594))

# [1.21.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.20.0...v1.21.0) (2026-08-08)


### Bug Fixes

* **netflix:** match AppTarget to real versionName + README install section ([53db8f6](https://github.com/ajstrick81/morphe-androidtv-patches/commit/53db8f62f9bebee71e4136b777b1e61549ed0c4a))


### Features

* **netflix:** default-on Clone, clearer ad-remover patch names ([d2f3d37](https://github.com/ajstrick81/morphe-androidtv-patches/commit/d2f3d375039a13673bc5267305f08ef0bfe31d2f))

# [1.20.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.19.0...v1.20.0) (2026-08-08)


### Bug Fixes

* **netflix:** verify gadget-injection fingerprint vs 13.0.1-25028 bytecode ([0485131](https://github.com/ajstrick81/morphe-androidtv-patches/commit/04851314ad4bc2c3ba61fc937334d790f529a8ab))


### Features

* **netflix:** add clone patch; clone installs+launches but hits DexGuard CertCheck ([812c54c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/812c54cf0542e48c666276c5425a1c5f4fbb73a7))
* **netflix:** add offset-free Frida appboot dumper + non-root runbook ([a491c75](https://github.com/ajstrick81/morphe-androidtv-patches/commit/a491c7532ab27512da59c4520a213607b515d714))
* **netflix:** BOTH ad kills PROVEN together, data-oracle-verified ([34fd3f6](https://github.com/ajstrick81/morphe-androidtv-patches/commit/34fd3f649b18c7e3fbfaac618c7e269de8d42bdb))
* **netflix:** crack native RJni_SignatureCheck — clone now runs past both anti-tampers ([0fa46f0](https://github.com/ajstrick81/morphe-androidtv-patches/commit/0fa46f0ce8174361ce7330b3385226bc1ca223e7))
* **netflix:** defeat DexGuard Java CertCheck; clone now reaches Gibbon startup ([8f99cfb](https://github.com/ajstrick81/morphe-androidtv-patches/commit/8f99cfb2b345517b13b0953fb9733d2fa36756d9))
* **netflix:** fold advertising-ID (GAID) minimization into privacy opt-in ([196e6c6](https://github.com/ajstrick81/morphe-androidtv-patches/commit/196e6c6c843876c04be55ce148e593a7efcc8458))
* **netflix:** opt-in "Minimize Network Fingerprint" privacy patch ([13a322c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/13a322cfc2499b7402ef80da602183f4b849d19f))
* **netflix:** PAUSE-AD KILL confirmed on-device (z() displayAd chokepoint) ([2d0e70a](https://github.com/ajstrick81/morphe-androidtv-patches/commit/2d0e70aeaf1ce24af73cc45ae7433924b11f0598))
* **netflix:** PROVEN ad kill via prepareAdBreakStates metadata.ads=[] ([52921be](https://github.com/ajstrick81/morphe-androidtv-patches/commit/52921bef5c1ed3b1ea82c03f8602a3a390be6a5f))
* **netflix:** scaffold frida-gadget injection patches for appboot capture ([b96f261](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b96f2616182816b866954d817ddd94a72533ef83))
* **netflix:** self-contained shippable ad-kill (script-mode gadget + reliability fix) ([e516efc](https://github.com/ajstrick81/morphe-androidtv-patches/commit/e516efc05ae3efb1170ab444efe4d0a3de35e35b))
* **testing:** guardrailed autonomous app-testing capability ([a78aa44](https://github.com/ajstrick81/morphe-androidtv-patches/commit/a78aa4422e862367f22ee949bce4b45ead7498c4))

# [1.19.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.18.1...v1.19.0) (2026-08-07)


### Features

* **paramount:** support v16.17.0 via shouldPlayAd gate; recommend v16.17 ([0f3d1ff](https://github.com/ajstrick81/morphe-androidtv-patches/commit/0f3d1ff63a755b6f732aef602c5d474d5caabaee))

## [1.18.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.18.0...v1.18.1) (2026-08-07)


### Bug Fixes

* **pluto:** skip DASH period strip on live (dynamic) manifests ([#89](https://github.com/ajstrick81/morphe-androidtv-patches/issues/89)) ([7ac68f9](https://github.com/ajstrick81/morphe-androidtv-patches/commit/7ac68f99cd8c2e80c3b697b6269ad2196d3bcfd7))

# [1.18.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.17.0...v1.18.0) (2026-08-01)


### Bug Fixes

* **twitch:** correct playerType-spoof layer, remove broken GrandDads layer ([42250c5](https://github.com/ajstrick81/morphe-androidtv-patches/commit/42250c524ef8799d7bd370ce88cb6e42dd407f9f))


### Features

* **twitch:** add two-layer ad suppression patch (untested) ([e39ed70](https://github.com/ajstrick81/morphe-androidtv-patches/commit/e39ed706e08f226da61eb00281f2182a37137c54))
* **twitch:** ship live ad-reduction (embed playerType + GrandDads + stitched-metadata) ([f79108f](https://github.com/ajstrick81/morphe-androidtv-patches/commit/f79108ffdce197a02a83a14a0204c6db52776223)), closes [#75](https://github.com/ajstrick81/morphe-androidtv-patches/issues/75)

# [1.17.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.16.0...v1.17.0) (2026-07-31)


### Features

* **pluto:** remove VOD ads via DASH period surgery (Skip ads Hook 5) ([#80](https://github.com/ajstrick81/morphe-androidtv-patches/issues/80)) ([901d617](https://github.com/ajstrick81/morphe-androidtv-patches/commit/901d6175d3736d2889b3b67eb17fab67a17d6bfe))

# [1.16.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.15.0...v1.16.0) (2026-07-30)


### Features

* **primevideo-native:** suppress TV-show preroll/mid-roll ads (regolith) ([35c4725](https://github.com/ajstrick81/morphe-androidtv-patches/commit/35c4725aa3d5f3052f602f332700f202f6aa6a26))

# [1.15.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.14.0...v1.15.0) (2026-07-27)


### Bug Fixes

* **primevideo-native:** skip decompression chunks to stop CURL 61 corruption ([9787c81](https://github.com/ajstrick81/morphe-androidtv-patches/commit/9787c8170e44eec3ce9d19e10b43351290139dbf))


### Features

* **primevideo-native:** working GOT/PLT import hook for in-process ad strip ([516017d](https://github.com/ajstrick81/morphe-androidtv-patches/commit/516017d20a21bd18c252d602cf783442003434d4))

# [1.14.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.13.0...v1.14.0) (2026-07-22)


### Features

* **disney:** add 26.12.1+rc1 to compatible targets ([fb8f3f4](https://github.com/ajstrick81/morphe-androidtv-patches/commit/fb8f3f4162e6c31155ddb72dc0a87aaeb8f8f39d))

# [1.13.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.12.3...v1.13.0) (2026-07-20)


### Features

* **tubi:** bump target to 10.28.5000 ([0050cc8](https://github.com/ajstrick81/morphe-androidtv-patches/commit/0050cc8f4ff2b27da668abb315ff0fe2e897cd75))

## [1.12.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.12.2...v1.12.3) (2026-07-18)


### Bug Fixes

* **hbomax:** support 7.7.0.78 and derive Patch 2 register dynamically ([d35a8b0](https://github.com/ajstrick81/morphe-androidtv-patches/commit/d35a8b043e1a2dacd69b17de7640ebc9a339b694))

## [1.12.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.12.1...v1.12.2) (2026-07-16)


### Bug Fixes

* **dns:** leave the zoar/hercule weblab blocks off pending proof ([21bb23c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/21bb23c149968b2e6ba233a33fcabf2b178704fd)), closes [#58](https://github.com/ajstrick81/morphe-androidtv-patches/issues/58)
* **dns:** stop blocking aiv-delivery.net — it breaks playback ([#58](https://github.com/ajstrick81/morphe-androidtv-patches/issues/58)) ([6a8217c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/6a8217c1ba874393abfc71c80a80dd70a371d7bf))

## [1.12.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.12.0...v1.12.1) (2026-07-15)


### Bug Fixes

* **dns:** correct malformed modifier separators and add a rule linter ([ad3c4fd](https://github.com/ajstrick81/morphe-androidtv-patches/commit/ad3c4fd9635ff3ab1e6618b6624ec35691b35ff7))

# [1.12.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.11.0...v1.12.0) (2026-07-12)


### Features

* **disney:** cover new DMP SGAI/SSAI VOD ad insertion pipeline ([57d0b76](https://github.com/ajstrick81/morphe-androidtv-patches/commit/57d0b76f07c498087843a39247a758cc44cf532a))

# [1.11.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.10.0...v1.11.0) (2026-07-12)


### Features

* **vix:** support 4.47.2_tv; re-anchor Innovid fingerprint on string ([#54](https://github.com/ajstrick81/morphe-androidtv-patches/issues/54)) ([37e3ec6](https://github.com/ajstrick81/morphe-androidtv-patches/commit/37e3ec6659a39befbd54cee9bf01bdb687f07c6c))

# [1.10.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.9.0...v1.10.0) (2026-07-04)


### Features

* **peacock:** DAI-swap ad suppression + Clone and Disable auto-updates ([2969316](https://github.com/ajstrick81/morphe-androidtv-patches/commit/296931651c3d50c49e88190286d087a23e2a5f32))
* **pluto:** add Clone and Disable auto-updates patches ([4358314](https://github.com/ajstrick81/morphe-androidtv-patches/commit/4358314cab49bd34a84fa17517f3394a49ea79d3))

# [1.9.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.8.0...v1.9.0) (2026-07-03)


### Features

* **pluto:** add certificate-pinning override for HTTPS inspection ([723ceeb](https://github.com/ajstrick81/morphe-androidtv-patches/commit/723ceebb3ee0987efb0991478b902b467bcd2076))
* **pluto:** strip ad-break timeline to remove VOD ads ([16cc76b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/16cc76b67468d692ef0c4c1f7b5789d8cc79883b))
* **pluto:** verify ad hooks against dex, add clickable-ads suppression ([575612f](https://github.com/ajstrick81/morphe-androidtv-patches/commit/575612f34caf006a040df1e200b02f03f31184c3))

# [1.8.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.7.0...v1.8.0) (2026-07-02)


### Bug Fixes

* **primevideo:** block additional Volley ad hosts ([b47e706](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b47e706d8597ba36ad66a2385a2e1ec07a123472))


### Features

* **primevideo:** add Clone Prime Video side-by-side install patch ([0ebea56](https://github.com/ajstrick81/morphe-androidtv-patches/commit/0ebea56de302d986a3e559a224c7e5e5affdab3b))

# [1.7.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.6.0...v1.7.0) (2026-06-27)


### Bug Fixes

* **dns:** match akamaized.net safe-harbor host by concatenated prefix ([b883df7](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b883df7853da554f75e0a184bafdb08988ddf709))


### Features

* **primevideo:** remove GMB send diagnostic patch, add DNS rules from live testing ([48b744b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/48b744bb136a49ecdaa8c7d3a5ed11e618e73d60))

# [1.6.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.5.7...v1.6.0) (2026-06-26)


### Bug Fixes

* **vix:** retarget Innovid hook to mount method, drop broken FreeWheel hook ([33cefba](https://github.com/ajstrick81/morphe-androidtv-patches/commit/33cefba404703be7f7da0cf02c25e8f3aab63206))


### Features

* add GMB send-direction diagnostic patch (debug-only) ([b0552cb](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b0552cb7f84a74b455bef5473b781328164c5fae))
* **primevideo dns:** v4.2 — add hercule trigger after live-session validation ([82c94cd](https://github.com/ajstrick81/morphe-androidtv-patches/commit/82c94cd445750966a73aad2e8d3e2efe1a8898c1))
* **primevideo dns:** v4.3 — optional general-tracker section (triaged) ([4182df0](https://github.com/ajstrick81/morphe-androidtv-patches/commit/4182df0c6594e966a596f49516b99a17c6b037e1))
* **primevideo:** add evidence-graded DNS ad-suppression list (dual-layer) ([c55bb0e](https://github.com/ajstrick81/morphe-androidtv-patches/commit/c55bb0e1e10ee82529a5b5102987c24b02f0582d))
* **primevideo:** block getVideoAds path on dual-use playback host ([940b91a](https://github.com/ajstrick81/morphe-androidtv-patches/commit/940b91aff4a56a347e44eaf498d7351dfb8f3cdd))
* **primevideo:** expand Volley ad-host block list from v3.6 session diff ([6f05cb5](https://github.com/ajstrick81/morphe-androidtv-patches/commit/6f05cb5a9922a24f9f50759083287ee571895f9e))
* **vix:** add "Override certificate pinning" companion patch ([1fcdccf](https://github.com/ajstrick81/morphe-androidtv-patches/commit/1fcdccf651d01cc1ee9e3ba2ddf45154b796fc1a))
* **vix:** block LuraPlayer linear (client-side VAST) ad-break scheduler ([1360354](https://github.com/ajstrick81/morphe-androidtv-patches/commit/1360354a9275a2fbcd1d363114876c5e9bef6c04))

## [1.5.7](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.5.6...v1.5.7) (2026-06-26)


### Bug Fixes

* **peacock:** remove blocking Thread.sleep() from ad-block interceptors ([f0d441d](https://github.com/ajstrick81/morphe-androidtv-patches/commit/f0d441de63adb39c33afc78ab1e28a7cbca1b5de))
* **peacock:** rewrite wrapClient() to use named class, not anonymous ([188b354](https://github.com/ajstrick81/morphe-androidtv-patches/commit/188b354c6551e5a3b958f526b84735ed5926001f))
* **peacock:** roll back to stable Layers 1-8 + fixed Layer 7 baseline for main ([c54992e](https://github.com/ajstrick81/morphe-androidtv-patches/commit/c54992e342e8e2bf51f5cd95454cd7219e0aaa2c))

## [1.5.6](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.5.5...v1.5.6) (2026-06-26)


### Bug Fixes

* **peacock:** fix Layer 7 VerifyError launch crash + re-add Layers 9-11 ([#32](https://github.com/ajstrick81/morphe-androidtv-patches/issues/32)) ([c5257dd](https://github.com/ajstrick81/morphe-androidtv-patches/commit/c5257dde17b6ae5b9d5fa6e9025d14788abe5337))

## [1.5.5](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.5.4...v1.5.5) (2026-06-26)


### Bug Fixes

* **peacock:** roll back to known-good Layers 1-8; remove launch-breaking Layers 9-10 ([#31](https://github.com/ajstrick81/morphe-androidtv-patches/issues/31)) ([3641c54](https://github.com/ajstrick81/morphe-androidtv-patches/commit/3641c54c2387b143168e7a199ec1c81cb7a86d58))

## [1.5.4](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.5.3...v1.5.4) (2026-06-25)


### Bug Fixes

* **peacock:** revert Layer 11 + SAS/VAC matcher that broke playback on v7.5.100 ([#29](https://github.com/ajstrick81/morphe-androidtv-patches/issues/29)) ([#30](https://github.com/ajstrick81/morphe-androidtv-patches/issues/30)) ([09f5c64](https://github.com/ajstrick81/morphe-androidtv-patches/commit/09f5c64a0b33569779e32d9a1fe55903980ca757)), closes [#27](https://github.com/ajstrick81/morphe-androidtv-patches/issues/27)

## [1.5.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.5.2...v1.5.3) (2026-06-25)


### Bug Fixes

* **peacock:** Layer 11 media-client coverage + SAS/VAC shard matching ([#27](https://github.com/ajstrick81/morphe-androidtv-patches/issues/27)) ([a132655](https://github.com/ajstrick81/morphe-androidtv-patches/commit/a132655743cff6cdf56e7ff65be3150952544759))

## [1.5.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.5.1...v1.5.2) (2026-06-25)


### Bug Fixes

* **peacock:** DNS-independent ad suppression — Sky SDK addon OkHttp client + New Relic agent kill ([#26](https://github.com/ajstrick81/morphe-androidtv-patches/issues/26)) ([5e592a4](https://github.com/ajstrick81/morphe-androidtv-patches/commit/5e592a4a23464c7ed6492cdd69b488f98beb06d8))

## [1.5.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.5.0...v1.5.1) (2026-06-23)


### Bug Fixes

* **mlbtv:** re-enable SSAI/DAI/TXXX blocking patches alongside overlay ([4cfcf7c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/4cfcf7c4b3a22a1352e87f25a250ee05c8f5d0a3))

# [1.5.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.107...v1.5.0) (2026-06-23)


### Features

* replace MLB At Bat SSAI/DAI blocking with ad-break overlay ([adc3d3f](https://github.com/ajstrick81/morphe-androidtv-patches/commit/adc3d3fa802a43c494e487e28472a0c40a26899b))

## [1.4.107](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.106...v1.4.107) (2026-06-23)


### Bug Fixes

* **primevideo:** replace non-existent allowAutoUpdates attribute with versionCode bump ([e758753](https://github.com/ajstrick81/morphe-androidtv-patches/commit/e75875319b5831a3da95b6d30758b47934020a29))

## [1.4.106](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.105...v1.4.106) (2026-06-23)


### Bug Fixes

* push new version with changes to Update Fingerprints.kt ([3775332](https://github.com/ajstrick81/morphe-androidtv-patches/commit/37753320a316f5e351a0cf5e628fc1ca29d06f39))

## [1.4.105](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.104...v1.4.105) (2026-06-23)


### Bug Fixes

* Peacock Layer 7 constructor coverage + HBO Max 7.5.0.73 support ([#21](https://github.com/ajstrick81/morphe-androidtv-patches/issues/21)) ([b4e862a](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b4e862af3b8e974d485c7e9634f08210ec52d647))

## [1.4.104](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.103...v1.4.104) (2026-06-22)


### Bug Fixes

* trigger release for Peacock ad-leak fixes and HBO Max 7.5.0.73 support ([dd1ba7b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/dd1ba7bb04fe87836ca69c6565b9ac2020ecd3be))

## [1.4.103](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.102...v1.4.103) (2026-06-22)


### Bug Fixes

* push new version while Updating proguard rules to include enforceAdBlock ([54e320a](https://github.com/ajstrick81/morphe-androidtv-patches/commit/54e320ac7d5f325770a1a7b02fd72a74d3b8da02))

## [1.4.102](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.101...v1.4.102) (2026-06-22)


### Bug Fixes

* push new version with Update Gradle job ID in release workflow ([2c014ff](https://github.com/ajstrick81/morphe-androidtv-patches/commit/2c014ff9876db633525baa7c9ba6b994b96a1df7))

## [1.4.101](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.100...v1.4.101) (2026-06-22)


### Bug Fixes

* push new version Update SkipAdsPatch.java ([cba3509](https://github.com/ajstrick81/morphe-androidtv-patches/commit/cba350941e1788d31ffb4c7d54c7fce2d0f12945))

## [1.4.100](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.99...v1.4.100) (2026-06-22)


### Bug Fixes

* gradlew clean: Reorder Gradle commands in release workflow ([8d93490](https://github.com/ajstrick81/morphe-androidtv-patches/commit/8d93490bae60ba7eb543fc41a451a3f3a3f7e391))

## [1.4.99](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.98...v1.4.99) (2026-06-22)


### Bug Fixes

* stale cache - force Update SkipAdsPatch.java ([55d678b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/55d678b79b9216cc4536566a60a69c72bd58ba24))

## [1.4.98](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.97...v1.4.98) (2026-06-22)


### Bug Fixes

* Implement ad blocking in Volley network layer ([9bc512b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/9bc512b9d3e2b327b59171a3343dae706ad0f3fe))
* push new version by Adding Volley dependency for Prime Video integration ([bc789ef](https://github.com/ajstrick81/morphe-androidtv-patches/commit/bc789ef5cae6bb72a4ce9b8390829abbeb72dc6b))

## [1.4.97](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.96...v1.4.97) (2026-06-21)


### Bug Fixes

* Add extendWith call in SkipAdsPatch.kt ([f0abe0d](https://github.com/ajstrick81/morphe-androidtv-patches/commit/f0abe0d531c519426610de3c0e6b8bc25480c9da))
* Update dependencies in build.gradle.kts ([be68275](https://github.com/ajstrick81/morphe-androidtv-patches/commit/be6827510874c3a39f05f86bd2c6c9d133b6e88b))
* Update Gradle wrapper to version 9.5.0 ([7fbf2d7](https://github.com/ajstrick81/morphe-androidtv-patches/commit/7fbf2d7471ef75333df59ecf5483e6ac66bc2823))
* Update Prime Video extension patch for merging DEX ([8a93773](https://github.com/ajstrick81/morphe-androidtv-patches/commit/8a93773fbff409f08929ff9e45022d66596e63be))

## [1.4.96](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.95...v1.4.96) (2026-06-21)


### Bug Fixes

* Update app.morphe.patches plugin version to 1.3.2 ([a625d8f](https://github.com/ajstrick81/morphe-androidtv-patches/commit/a625d8f6aacd5b541ee958c5f304039f68982ba5))

## [1.4.95](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.94...v1.4.95) (2026-06-21)


### Bug Fixes

* Enhance logging for ad group stripping methods ([b1a7381](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b1a7381761476bc7644d7527f11c6a18b0f8fde0))

## [1.4.94](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.93...v1.4.94) (2026-06-21)


### Bug Fixes

* Refactor SkipAdsPatch documentation and remove seek method ([20cf0bd](https://github.com/ajstrick81/morphe-androidtv-patches/commit/20cf0bd5f59af60f09d85311fd50d49eb015a9b5))

## [1.4.93](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.92...v1.4.93) (2026-06-21)


### Bug Fixes

* push new version via Update ParamountPatch for v16.12.0 compatibility ([8ae32cc](https://github.com/ajstrick81/morphe-androidtv-patches/commit/8ae32ccd5070f2ce69841e3de2947819f49b55fc))

## [1.4.92](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.91...v1.4.92) (2026-06-21)


### Bug Fixes

* push new version via Refine skipAdsPatch description and add comments ([f92dcc3](https://github.com/ajstrick81/morphe-androidtv-patches/commit/f92dcc3278094e1ffc86431b4cafffc7bc0f10ce))

## [1.4.91](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.90...v1.4.91) (2026-06-21)


### Bug Fixes

* Refactor URL blocking logic in PeacockWebViewHelper ([beac284](https://github.com/ajstrick81/morphe-androidtv-patches/commit/beac284f95904045745a59d94dfd26b8b1a4d524))

## [1.4.90](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.89...v1.4.90) (2026-06-21)


### Bug Fixes

* Refactor ad-break fetch coroutine handling ([7f1bb26](https://github.com/ajstrick81/morphe-androidtv-patches/commit/7f1bb26b6b2ddc3e39fb56c671383c4146295ad6))

## [1.4.89](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.88...v1.4.89) (2026-06-20)


### Bug Fixes

* Refactor SkipAdsPatch by removing unused hooks ([e1c3302](https://github.com/ajstrick81/morphe-androidtv-patches/commit/e1c3302bf7751b18a96df444ea3c7a5740fc04e7))
* Remove unnecessary closing parentheses in Fingerprints.kt ([8f211f3](https://github.com/ajstrick81/morphe-androidtv-patches/commit/8f211f3c237f40f48280af5a332b4c63127bd558))

## [1.4.88](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.87...v1.4.88) (2026-06-20)


### Bug Fixes

* Implement fingerprints for ad playback and metrics ([65a6878](https://github.com/ajstrick81/morphe-androidtv-patches/commit/65a6878006cbddd90b7e7b953b82c65ce1e8c865))

## [1.4.87](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.86...v1.4.87) (2026-06-20)


### Bug Fixes

* Revise ad suppression fingerprints for Fox One ([dad7e6f](https://github.com/ajstrick81/morphe-androidtv-patches/commit/dad7e6fcd07829e5abeee1239fc8264bdc26549a))

## [1.4.86](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.85...v1.4.86) (2026-06-20)


### Bug Fixes

* push new version with Update ad suppression patch for Yospace SSAI ([38d9168](https://github.com/ajstrick81/morphe-androidtv-patches/commit/38d916832cea3945eced94a7f5b6de83879ae63d))

## [1.4.85](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.84...v1.4.85) (2026-06-19)


### Bug Fixes

* Refactor metadata handling and patch DAI events ([ec8c6cc](https://github.com/ajstrick81/morphe-androidtv-patches/commit/ec8c6cc9d17d6617f80c4359616d56cb0afac6ed))

## [1.4.84](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.83...v1.4.84) (2026-06-19)


### Bug Fixes

* Refactor TXXX metadata dispatch handling ([520358e](https://github.com/ajstrick81/morphe-androidtv-patches/commit/520358ef3c8b6bfa0e82fa29da39109ee4218cba))

## [1.4.83](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.82...v1.4.83) (2026-06-18)


### Bug Fixes

* push new version: Enhance documentation for ad delivery and SSAI handling ([8fe99d7](https://github.com/ajstrick81/morphe-androidtv-patches/commit/8fe99d78ad8a2405f9a81ef98829b5cbfba53a12))
* Refactor ad delivery architecture comments in AtBatFingerprints.kt ([84da6e7](https://github.com/ajstrick81/morphe-androidtv-patches/commit/84da6e776d86f759931d49c292a3727b80535699))

## [1.4.82](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.81...v1.4.82) (2026-06-18)


### Bug Fixes

* Morphe patch error: Refactor FoxPlayerClearVodAdsFingerprint definition ([c3edc0c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/c3edc0c9306ee724d4bab477b240bdf3ddb9213c))

## [1.4.81](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.80...v1.4.81) (2026-06-18)


### Bug Fixes

* Refactor patches and update fingerprint comments ([8bee5e3](https://github.com/ajstrick81/morphe-androidtv-patches/commit/8bee5e3d66f4d33d79f31fc9e51e428a126e1257))

## [1.4.80](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.79...v1.4.80) (2026-06-17)


### Bug Fixes

* Refactor MLB At Bat ad patches for clarity and functionality ([42f0d5a](https://github.com/ajstrick81/morphe-androidtv-patches/commit/42f0d5a67c56ab8b7f9cf3f51a75bfd9257d6c93))
* Refactor MLB At Bat ad suppression patches ([0532f64](https://github.com/ajstrick81/morphe-androidtv-patches/commit/0532f6487570ef419f180f5043f8cc82c412497b))

## [1.4.79](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.78...v1.4.79) (2026-06-17)


### Bug Fixes

* Refactor comments and patch descriptions in AtBatPatch ([aafcfe5](https://github.com/ajstrick81/morphe-androidtv-patches/commit/aafcfe5b8514d0408bf2dc7b01e85cf697db2a78))

## [1.4.78](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.77...v1.4.78) (2026-06-17)


### Bug Fixes

* Refactor ad break logic and update comments ([f8e340e](https://github.com/ajstrick81/morphe-androidtv-patches/commit/f8e340e2e48b415e83c392e4a608b9c3862c725a))

## [1.4.77](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.76...v1.4.77) (2026-06-17)


### Bug Fixes

* Update patch notes and adjust return types for suspend functions ([c8eb1f5](https://github.com/ajstrick81/morphe-androidtv-patches/commit/c8eb1f5cfc5ce86c0669671b3e7aeb78c6b1e17b))

## [1.4.76](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.75...v1.4.76) (2026-06-17)


### Bug Fixes

* push new version with Update ad patch fingerprints for MLB At Bat ([1aac811](https://github.com/ajstrick81/morphe-androidtv-patches/commit/1aac8110d104ea6ef5dfbf56179efe2189b568be))
* Refactor AtBatPatch for clarity and structure ([fbcd024](https://github.com/ajstrick81/morphe-androidtv-patches/commit/fbcd024b288acb7343fdf5b4ee499f9d6b42db22))

## [1.4.75](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.74...v1.4.75) (2026-06-16)


### Bug Fixes

* Refactor Fingerprints.kt for ad event suppression ([eec1fd6](https://github.com/ajstrick81/morphe-androidtv-patches/commit/eec1fd6082f207602ce496818d70bd24aceb4809))

## [1.4.74](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.73...v1.4.74) (2026-06-16)


### Bug Fixes

* Update FreewheelModuleSkipFingerprint definition ([5e0306e](https://github.com/ajstrick81/morphe-androidtv-patches/commit/5e0306e0a6f86d27da137d59bee17de66a585cbe))

## [1.4.73](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.72...v1.4.73) (2026-06-16)


### Bug Fixes

* Change compatibility from ATBAT_TV to MLB_TV ([6eb87fb](https://github.com/ajstrick81/morphe-androidtv-patches/commit/6eb87fb399625fc96ab9828a0ed5228e83ddea5f))
* Modify AtBatPatch for MLB At Bat compatibility ([7638422](https://github.com/ajstrick81/morphe-androidtv-patches/commit/7638422dbbcedd9de3e4aea9b6925edf8a5afd83))

## [1.4.72](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.71...v1.4.72) (2026-06-16)


### Bug Fixes

* push update for addition of MLB.tv to repo ([af7d735](https://github.com/ajstrick81/morphe-androidtv-patches/commit/af7d735729e017aeb2328c4eda836f1230b60847))
* Rename patch from 'MLB At Bat' to 'MLB.tv' ([07af607](https://github.com/ajstrick81/morphe-androidtv-patches/commit/07af607dea512607de8210118b1af78d319c06c8))

## [1.4.71](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.70...v1.4.71) (2026-06-15)


### Bug Fixes

* Fix formatting of method reference in ParamountPatch.kt ([9d26013](https://github.com/ajstrick81/morphe-androidtv-patches/commit/9d2601368c34d6dea1528195c36ed61ae79ac886))

## [1.4.70](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.69...v1.4.70) (2026-06-15)


### Bug Fixes

* Refactor ParamountPatch for ad suppression mechanism ([7f8f06f](https://github.com/ajstrick81/morphe-androidtv-patches/commit/7f8f06fa5befef65dfde245e56e67ab1f1de06fb))
* Refactor VOD SSAI and pause ads fingerprint strategies ([cbb0117](https://github.com/ajstrick81/morphe-androidtv-patches/commit/cbb0117efda945e60b3fa78dcc11277f3f26ae69))
* Update ParamountPatch to suppress VOD and pause ads ([2bd6988](https://github.com/ajstrick81/morphe-androidtv-patches/commit/2bd698808bbfde794ca2adb347849b85543d86ff))

## [1.4.69](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.68...v1.4.69) (2026-06-14)


### Bug Fixes

* new version push by adding target version to PARAMOUNT_TV compatibility ([ac43dd1](https://github.com/ajstrick81/morphe-androidtv-patches/commit/ac43dd1dbb4c92abc96f717beb5c1fc8c944dd1f))

## [1.4.68](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.67...v1.4.68) (2026-06-14)


### Bug Fixes

* push new version with Update Disney+ compatibility targets ([ef74d13](https://github.com/ajstrick81/morphe-androidtv-patches/commit/ef74d136763c00195ca18390dad3fbff64eaa147))

## [1.4.67](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.66...v1.4.67) (2026-06-13)


### Bug Fixes

* new version and Enhance AdBlockInterceptor with randomized responses ([007e8c6](https://github.com/ajstrick81/morphe-androidtv-patches/commit/007e8c6559bc40c538e66de6bb18d7d8b146055b))

## [1.4.66](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.65...v1.4.66) (2026-06-13)


### Bug Fixes

* push new version with refactor comments and logic in PeacockWebViewHelper ([2fa200f](https://github.com/ajstrick81/morphe-androidtv-patches/commit/2fa200ff70dbf1d62f22659c1e3bfbdbc6db5ce4))

## [1.4.65](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.64...v1.4.65) (2026-06-13)


### Bug Fixes

* push version with update Fingerprints.kt for ad playback state handling ([055ad5f](https://github.com/ajstrick81/morphe-androidtv-patches/commit/055ad5fc7ce6ee8399f937943267f8bec3c8dc95))

## [1.4.64](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.63...v1.4.64) (2026-06-13)


### Bug Fixes

* push new version and Update instruction index in SkipAdsPatch.kt ([056ade6](https://github.com/ajstrick81/morphe-androidtv-patches/commit/056ade686ff71319bcfbabf51c76b05128683c43))

## [1.4.63](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.62...v1.4.63) (2026-06-13)


### Bug Fixes

* Add client cert request handling and improve comments ([c60a808](https://github.com/ajstrick81/morphe-androidtv-patches/commit/c60a808c522d1df1e1a761cd7bc0331a0ab572bd))

## [1.4.62](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.61...v1.4.62) (2026-06-13)


### Bug Fixes

* new version Refactor WebViewClient interception logic ([1ae2b03](https://github.com/ajstrick81/morphe-androidtv-patches/commit/1ae2b0368f639dacb3f7e5a8a7f82a800ed2dae1))

## [1.4.61](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.60...v1.4.61) (2026-06-13)


### Bug Fixes

* push new version Refactor PeacockWebViewHelper for clarity and safety ([060680f](https://github.com/ajstrick81/morphe-androidtv-patches/commit/060680fac74817f05a2d331b622b1ff544fc7402))

## [1.4.60](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.59...v1.4.60) (2026-06-13)


### Bug Fixes

* update and Improve comments in Fingerprints.kt for XTVWebView ([bc4d815](https://github.com/ajstrick81/morphe-androidtv-patches/commit/bc4d81536923685d624639ead1772d96d6231ea5))

## [1.4.59](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.58...v1.4.59) (2026-06-12)


### Bug Fixes

* new version and Enhance skipAdsPatch with WebView interception ([9fab827](https://github.com/ajstrick81/morphe-androidtv-patches/commit/9fab8275292d6f0c24b38530f12bd94efcc6cc85))
* push new version with refactor SkipAdsPatch for clarity and efficiency ([a3ab178](https://github.com/ajstrick81/morphe-androidtv-patches/commit/a3ab178ffde8d9ba8af3bc511b9ce3d27102cef5))

## [1.4.58](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.57...v1.4.58) (2026-06-12)


### Bug Fixes

* Refactor ad injection method to avoid VerifyErrors ([7598779](https://github.com/ajstrick81/morphe-androidtv-patches/commit/75987792f27a8049af5e1cea353faee062a601fb))

## [1.4.57](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.56...v1.4.57) (2026-06-12)


### Bug Fixes

* Refactor AdBlockInterceptor injection method ([e5f4c43](https://github.com/ajstrick81/morphe-androidtv-patches/commit/e5f4c4382b6b70b00f78fc8bd5b4249918b6e73d))

## [1.4.56](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.55...v1.4.56) (2026-06-11)


### Bug Fixes

* push new version update Fingerprints.kt ([15fabeb](https://github.com/ajstrick81/morphe-androidtv-patches/commit/15fabebf35794d7fa356e93286aaba9ee2ad7cdd))

## [1.4.55](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.54...v1.4.55) (2026-06-11)


### Bug Fixes

* Delete obsolete ProGuard rules for extensions ([40f15c6](https://github.com/ajstrick81/morphe-androidtv-patches/commit/40f15c6579a2007d1967e67554a66ebe487c3939))

## [1.4.54](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.53...v1.4.54) (2026-06-10)


### Bug Fixes

* Refactor supplementaryAdsPatch to remove interstitial ad hook ([89a5c12](https://github.com/ajstrick81/morphe-androidtv-patches/commit/89a5c125186db152ae7d30b5ab75d3475bdcc01a))

## [1.4.53](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.52...v1.4.53) (2026-06-10)


### Bug Fixes

* Add four new hooks for ad suppression and opt-out ([daafb60](https://github.com/ajstrick81/morphe-androidtv-patches/commit/daafb606f3f96bb73cd30d3c35c87cea75cdb2e4))

## [1.4.52](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.51...v1.4.52) (2026-06-09)


### Bug Fixes

* force new version with update Fingerprints.kt ([a9028f7](https://github.com/ajstrick81/morphe-androidtv-patches/commit/a9028f7f6b6919a28929b2c7adfc2aeb5084a581))

## [1.4.51](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.50...v1.4.51) (2026-06-09)


### Bug Fixes

* Refactor ad playback strategy for improved performance ([aafdbcd](https://github.com/ajstrick81/morphe-androidtv-patches/commit/aafdbcdd5bdbfa00bfadf071015d8b96bbef11d5))

## [1.4.50](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.49...v1.4.50) (2026-06-09)


### Bug Fixes

* new version and enhance GMB diagnostic logging with inline smali ([c0da5ec](https://github.com/ajstrick81/morphe-androidtv-patches/commit/c0da5ec07a68a8966fd571d8d62b1c858a98f6a7))

## [1.4.49](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.48...v1.4.49) (2026-06-08)


### Bug Fixes

* push updated and enhance comments for SkipAdsPatch functionality ([9dbad4a](https://github.com/ajstrick81/morphe-androidtv-patches/commit/9dbad4a8d3cb4552037e02784d4f5b0daad16243))

## [1.4.48](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.47...v1.4.48) (2026-06-08)


### Bug Fixes

* push new version with update Fingerprints.kt ([5ec69a7](https://github.com/ajstrick81/morphe-androidtv-patches/commit/5ec69a72b9f5df4014124047d5684cfae1b23f53))

## [1.4.47](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.46...v1.4.47) (2026-06-05)


### Bug Fixes

* Refactor ad playback state handling in SkipAdsPatch ([cb0b454](https://github.com/ajstrick81/morphe-androidtv-patches/commit/cb0b454f85b9cef1e8b8625f425320d8fc160686))

## [1.4.46](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.45...v1.4.46) (2026-06-05)


### Bug Fixes

* force new version update Fingerprints.kt ([a4747fb](https://github.com/ajstrick81/morphe-androidtv-patches/commit/a4747fb1e2a789ce72c6c58c15bdbfdba0e25308))

## [1.4.45](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.44...v1.4.45) (2026-06-04)


### Bug Fixes

* force new version update Fingerprints.kt ([201af65](https://github.com/ajstrick81/morphe-androidtv-patches/commit/201af65cb7aa8251c5da327e503fbf7138ae23a5))

## [1.4.44](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.43...v1.4.44) (2026-06-04)


### Bug Fixes

* push new version update Fingerprints.kt ([79c0575](https://github.com/ajstrick81/morphe-androidtv-patches/commit/79c057584f444f6a682241685bd90230f4d22f0f))

## [1.4.43](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.42...v1.4.43) (2026-06-04)


### Bug Fixes

* Update Fingerprints: Remove and add SDK fingerprints ([36f3bd5](https://github.com/ajstrick81/morphe-androidtv-patches/commit/36f3bd5e023e55a49473ad5f92451f4f4a076597))

## [1.4.42](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.41...v1.4.42) (2026-06-03)


### Bug Fixes

* force version update via SkipAdsPatch.kt ([4c5bf0d](https://github.com/ajstrick81/morphe-androidtv-patches/commit/4c5bf0d82e8389e21e0d6ac4411e30d1cf6662b5))

## [1.4.41](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.40...v1.4.41) (2026-06-03)


### Bug Fixes

* Refactor Fingerprints.kt with updated patch strategies ([4c45180](https://github.com/ajstrick81/morphe-androidtv-patches/commit/4c4518027d6d711475e22d932e8c777ef3bece45))

## [1.4.40](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.39...v1.4.40) (2026-06-02)


### Bug Fixes

* push version update through Fingerprints.kt ([54336ae](https://github.com/ajstrick81/morphe-androidtv-patches/commit/54336aed6019be759d1664c5eea888a05c0af523))

## [1.4.39](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.38...v1.4.39) (2026-06-02)


### Bug Fixes

* Refactor SkipAdsPatch to simplify ad handling ([7eaede7](https://github.com/ajstrick81/morphe-androidtv-patches/commit/7eaede7510ae55a56a1c58d77d16e41c32bd0dec))

## [1.4.38](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.37...v1.4.38) (2026-06-02)


### Bug Fixes

* push new version through update of SkipAdsPatch.kt ([f58ac6b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/f58ac6be345a9589f05f43d127d427eca512edb9))
* pushing new version by updating Fingerprints.kt ([ab4ba28](https://github.com/ajstrick81/morphe-androidtv-patches/commit/ab4ba28d2266e2851aaa8f5cc41ca92cef79099e))
* Refactor Fingerprints.kt package and imports ([e39c4d6](https://github.com/ajstrick81/morphe-androidtv-patches/commit/e39c4d626b6261c529a89cf6dfb78d1e7205279d))
* Rename package in Fingerprints.kt ([4f6bd18](https://github.com/ajstrick81/morphe-androidtv-patches/commit/4f6bd18da4714f42140a956d4c9a4458eb99409a))

## [1.4.37](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.36...v1.4.37) (2026-06-02)


### Bug Fixes

* Update comments and method name for ad pause patch ([1a06d95](https://github.com/ajstrick81/morphe-androidtv-patches/commit/1a06d95ee5b293e1e52b49d66f1abfc6565a0817))

## [1.4.36](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.35...v1.4.36) (2026-06-02)


### Bug Fixes

* Refine Paramount patch for ad handling ([cbe5e59](https://github.com/ajstrick81/morphe-androidtv-patches/commit/cbe5e5904f2dfcb1ebeb4f53bf065c35da7ebb2c))

## [1.4.35](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.34...v1.4.35) (2026-06-02)


### Bug Fixes

* Refactor DisneyPatch for clarity and updates ([b626bd1](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b626bd175b1029a6dd1c0b433987c464b19167c1))

## [1.4.34](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.33...v1.4.34) (2026-06-01)


### Bug Fixes

* Change compatibility from PARAMOUNT_PLUS_TV to PARAMOUNT_TV ([96dc1a8](https://github.com/ajstrick81/morphe-androidtv-patches/commit/96dc1a873621549517c28df0b2cbcc7be501553d))
* Refactor PauseAdOverlayFingerprint custom logic ([70c4804](https://github.com/ajstrick81/morphe-androidtv-patches/commit/70c4804acd3c9785271dbb878df5e9a3899558b2))

## [1.4.33](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.32...v1.4.33) (2026-06-01)


### Bug Fixes

* Update Fingerprints.kt for Disney+ Android TV v26.8.0rc6 ([5140813](https://github.com/ajstrick81/morphe-androidtv-patches/commit/5140813ad11756cbd3134f92b243a5d3d08fbb7e))

## [1.4.32](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.31...v1.4.32) (2026-06-01)


### Bug Fixes

* Enhance Skip Ads patch with compatibility check ([2158994](https://github.com/ajstrick81/morphe-androidtv-patches/commit/215899498531185b6799ef8e6a465f183c68edb4))

## [1.4.31](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.30...v1.4.31) (2026-06-01)


### Bug Fixes

* Simplify SkipAdsPatch description and clean up code ([ab3e2bf](https://github.com/ajstrick81/morphe-androidtv-patches/commit/ab3e2bfa268071f85c4a1636a687a0b036f5a0b6))

## [1.4.30](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.29...v1.4.30) (2026-06-01)


### Bug Fixes

* Refactor Fingerprints.kt for Fox One integration ([23bdb4e](https://github.com/ajstrick81/morphe-androidtv-patches/commit/23bdb4eab64959710996db57ac23758424634d5f))
* Refactor imports in Fingerprints.kt ([07ae48c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/07ae48c9b0a4e5d0dbc70d591ed99fcd71097e42))
* Rename patch from Fox One to Fox Sports ([ae60e8b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/ae60e8bf98ed90cb54e322a0abdfa0f14fd28807))

## [1.4.29](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.28...v1.4.29) (2026-05-31)


### Bug Fixes

* Update comments and add new ad server checks ([a39195d](https://github.com/ajstrick81/morphe-androidtv-patches/commit/a39195d92bd3ea1810c8672a8642771f92aac4b5))

## [1.4.28](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.27...v1.4.28) (2026-05-31)


### Bug Fixes

* add Tubi ad domains block in SkipAdsPatch ([bca79ee](https://github.com/ajstrick81/morphe-androidtv-patches/commit/bca79ee15d39d7ffb64563b8d17ca9e009758247))

## [1.4.27](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.26...v1.4.27) (2026-05-30)


### Bug Fixes

* Add ad suppression hooks for Tubi video player ([13b66fa](https://github.com/ajstrick81/morphe-androidtv-patches/commit/13b66fa1a4b5d62e5e6ef9beb4a6257c4ae904e7))
* Implement comprehensive ad suppression mechanisms ([421f039](https://github.com/ajstrick81/morphe-androidtv-patches/commit/421f0391c5b6d4179f550560d0fea757e2a158b2))

## [1.4.26](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.25...v1.4.26) (2026-05-30)


### Bug Fixes

* Change default namespace for extensions ([d4b6334](https://github.com/ajstrick81/morphe-androidtv-patches/commit/d4b63344b26ecaf15cb7ba1903789ac33664afd0))

## [1.4.25](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.24...v1.4.25) (2026-05-30)


### Bug Fixes

* Fix check-cast for shouldBlock return type to stop app crash ([090bbc0](https://github.com/ajstrick81/morphe-androidtv-patches/commit/090bbc0a049a2d5ff9741ade374c69594a9342ca))

## [1.4.24](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.23...v1.4.24) (2026-05-30)


### Bug Fixes

* Update method invocation in SkipAdsPatch.kt to avoid app crash on startup ([8bd5c84](https://github.com/ajstrick81/morphe-androidtv-patches/commit/8bd5c84e2dc44a3cfdf36b2a828ec4bbda9cb04a))

## [1.4.23](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.22...v1.4.23) (2026-05-30)


### Bug Fixes

* Refactor comments in SkipAdsPatch.kt to avoid app crash ([0b1bd23](https://github.com/ajstrick81/morphe-androidtv-patches/commit/0b1bd2393740d099e0c4b2d793933dfca79f5706))

## [1.4.22](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.21...v1.4.22) (2026-05-30)


### Bug Fixes

* Implement ad request interception in TubiWebClient ([a7342b1](https://github.com/ajstrick81/morphe-androidtv-patches/commit/a7342b1e2784859010b669b2add0e69c13e651f8))

## [1.4.21](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.20...v1.4.21) (2026-05-30)


### Bug Fixes

* Add fingerprints for FoxIma stream requests ([d435003](https://github.com/ajstrick81/morphe-androidtv-patches/commit/d43500327ac868bb454defa76427b2d6acbed29f))

## [1.4.20](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.19...v1.4.20) (2026-05-29)


### Bug Fixes

* Update package name for HBO Max Android TV compatibility ([9e033ad](https://github.com/ajstrick81/morphe-androidtv-patches/commit/9e033adb2bf4312e00948dd2e704e08ab0687cd7))

## [1.4.19](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.18...v1.4.19) (2026-05-29)


### Bug Fixes

* Refactor Helio ad fingerprints and coroutine handling ([04c817e](https://github.com/ajstrick81/morphe-androidtv-patches/commit/04c817ea310e65b8cebb922a9b6a2962cc3ce1d9))

## [1.4.18](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.17...v1.4.18) (2026-05-29)


### Bug Fixes

* push Update SkipAdsPatch.kt to test Peacock ([903c74d](https://github.com/ajstrick81/morphe-androidtv-patches/commit/903c74d68a5462ecd14cd98c4dc10958fd27dfc4))

## [1.4.17](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.16...v1.4.17) (2026-05-28)


### Bug Fixes

* push version update through Fingerprints.kt ([b20232e](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b20232e4f539ad026dc91e661b5567674443fb82))

## [1.4.16](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.15...v1.4.16) (2026-05-28)


### Bug Fixes

* add AppTarget for Disney and update HBO Max compatibility name for Android TV ([bacee4a](https://github.com/ajstrick81/morphe-androidtv-patches/commit/bacee4a39555170a79cecb391bd57e9d3ae3fc18))

## [1.4.15](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.14...v1.4.15) (2026-05-28)


### Bug Fixes

* rollback update Fingerprints.kt ([556efdd](https://github.com/ajstrick81/morphe-androidtv-patches/commit/556efdd3bb60043e2b434db97006fe22fe12c356))

## [1.4.14](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.13...v1.4.14) (2026-05-27)


### Bug Fixes

* Refactor comments for clarity in SkipAdsPatch.kt ([2114aa6](https://github.com/ajstrick81/morphe-androidtv-patches/commit/2114aa6b1307cbc99ccc1c5945b4d763ce4e6543))

## [1.4.13](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.12...v1.4.13) (2026-05-27)


### Bug Fixes

* Update SkipAdsPatch to use invoke-static/range ([a3ca8bf](https://github.com/ajstrick81/morphe-androidtv-patches/commit/a3ca8bfd260ce363617cdce103bc037542c2bba8))

## [1.4.12](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.11...v1.4.12) (2026-05-26)


### Bug Fixes

* Delete patches/src/main/kotlin/ajstrick81/morphe/patches/primevideo/misc/permissions directory ([65515b9](https://github.com/ajstrick81/morphe-androidtv-patches/commit/65515b92873265ae44faefc96e061c25b52fe33e))

## [1.4.11](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.10...v1.4.11) (2026-05-26)


### Bug Fixes

* Update SkipAdsPatch.kt ([b1abecd](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b1abecdca6419abd6c32bc84baa4efed79fe7157))

## [1.4.10](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.9...v1.4.10) (2026-05-25)


### Bug Fixes

* Implement Nowtilus kill switch in HBOAdsPatch ([c95084b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/c95084b2beea95de31216169dfe5362999b229de))

## [1.4.9](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.8...v1.4.9) (2026-05-25)


### Bug Fixes

* Refactor code for 'HBO Max - Disable Ads' ([f55ebc2](https://github.com/ajstrick81/morphe-androidtv-patches/commit/f55ebc29dd0f128d647b1a84c463a88aa5d42c3a))

## [1.4.8](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.7...v1.4.8) (2026-05-25)


### Bug Fixes

* Refactor Fingerprints for ad request and timeline builders ([506a49c](https://github.com/ajstrick81/morphe-androidtv-patches/commit/506a49cde31a23c1a284445edfe2888d17dd5ea6))

## [1.4.7](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.6...v1.4.7) (2026-05-25)


### Bug Fixes

* Modify BoltNonLinearAdsRequest fingerprint for JSON key ([fb28017](https://github.com/ajstrick81/morphe-androidtv-patches/commit/fb28017b792ed5b0278df849e58206578f0ee6d6))

## [1.4.6](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.5...v1.4.6) (2026-05-25)


### Bug Fixes

* Refactor HBOAdsPatch for clarity and efficiency ([2a47b14](https://github.com/ajstrick81/morphe-androidtv-patches/commit/2a47b14538e338e83f7e06edd8bada1afc44975f))

## [1.4.5](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.4...v1.4.5) (2026-05-25)


### Bug Fixes

* Fix typo in SSAI parsing failure string ([38c04a6](https://github.com/ajstrick81/morphe-androidtv-patches/commit/38c04a6962b3b275b23d9f0fe4419dc3f9fe8c09))

## [1.4.4](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.3...v1.4.4) (2026-05-25)


### Bug Fixes

* Update HBO Max package name to com.wbd.stream ([6b0c55d](https://github.com/ajstrick81/morphe-androidtv-patches/commit/6b0c55d26300ab774e3d65fd7598382011624e84))

## [1.4.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.2...v1.4.3) (2026-05-25)


### Bug Fixes

* Update HBO Max package name in AppCompatibilities ([b374810](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b374810cb92206b34b8bb5725afe54e51711ce5a))

## [1.4.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.1...v1.4.2) (2026-05-25)


### Bug Fixes

* Update AppCompatibilities.kt to include HBOmax ([99bee43](https://github.com/ajstrick81/morphe-androidtv-patches/commit/99bee43fc262767c630cd293e5d286d4fe317b0d))

## [1.4.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.4.0...v1.4.1) (2026-05-24)


### Bug Fixes

* Update returnType in ImaSdkFactoryFingerprint ([ed7ed27](https://github.com/ajstrick81/morphe-androidtv-patches/commit/ed7ed2744626527d2755ca426d0555fdc37a8b41))

# [1.4.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.3.1...v1.4.0) (2026-05-24)


### Features

* restructure Paramount+ patch with separate Fingerprints file ([badd2c2](https://github.com/ajstrick81/morphe-androidtv-patches/commit/badd2c281981becff17d529d58961ec2caa10d59))

## [1.3.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.3.0...v1.3.1) (2026-05-19)


### Bug Fixes

* return null from ImaSdkFactory.zzb to prevent AdsLoader creation ([71d02aa](https://github.com/ajstrick81/morphe-androidtv-patches/commit/71d02aab549dd01bc00176b3af0e9f32f8f43c50))

# [1.3.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.2.0...v1.3.0) (2026-05-19)


### Bug Fixes

* pin Paramount+ to v16.8.0 ([250eae2](https://github.com/ajstrick81/morphe-androidtv-patches/commit/250eae26bf5da15fa8b19d69306e5fe4b417c953))


### Features

* update app names for Paramount and Disney Plus ([a6450cf](https://github.com/ajstrick81/morphe-androidtv-patches/commit/a6450cfdfc489ef645afd69922ef770210150669))

# [1.2.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.1.3...v1.2.0) (2026-05-19)


### Features

* initial Paramount+ and Disney+ ad blocking release ([9ae71e6](https://github.com/ajstrick81/morphe-androidtv-patches/commit/9ae71e63c3060b2b495e49591d3d7c81efe01d18))

## [1.1.3](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.1.2...v1.1.3) (2026-05-19)


### Bug Fixes

* Add Gradle credentials setup in release workflow via Morphe tutorial ([cdc695e](https://github.com/ajstrick81/morphe-androidtv-patches/commit/cdc695e0b72e1e24d16d15769553b2ec023376a9))
* Clarify patch compatibility for Paramount versions ([6dfb89d](https://github.com/ajstrick81/morphe-androidtv-patches/commit/6dfb89d875afbdbec3a1392d16544d7ed42cc336))
* Make gradlew executable in release workflow ([e0bc1ff](https://github.com/ajstrick81/morphe-androidtv-patches/commit/e0bc1fff7a0b5985b69436fb15ced00b07b9909e))
* update Gradle wrapper to 9.4.1 ([a0c8799](https://github.com/ajstrick81/morphe-androidtv-patches/commit/a0c8799e4dbbb0bbd69fb8221a2f572d63fa1205))
* Update release workflow permissions and build steps ([bdc2476](https://github.com/ajstrick81/morphe-androidtv-patches/commit/bdc24760520ed7cf6b1d0db742f8910dda9372a2))

## [1.1.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.1.1...v1.1.2) (2026-05-18)


### Bug Fixes

* trigger release with Gradle credentials fix ([26459d4](https://github.com/ajstrick81/morphe-androidtv-patches/commit/26459d44339e1dc5e541c1afb1981decea348639))


Release v1.1.2

## [1.1.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.1.0...v1.1.1) (2026-05-18)


### Bug Fixes

* resolve Gradle credentials for publish step ([0a3e95b](https://github.com/ajstrick81/morphe-androidtv-patches/commit/0a3e95b0b595453727c6496c7a08a16e440e3494))


Release v1.1.1

# [1.1.0](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.0.2...v1.1.0) (2026-05-18)


### Features

* initial Paramount+ and Disney+ ad blocking patches ([dca286e](https://github.com/ajstrick81/morphe-androidtv-patches/commit/dca286eea91711f896674136521435cf74bb208d))


Release v1.1.0

## [1.0.2](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.0.1...v1.0.2) (2026-05-18)


### Bug Fixes

* trigger initial patch release ([b9ec362](https://github.com/ajstrick81/morphe-androidtv-patches/commit/b9ec3621e4ff462492d2d6f081a9370239f712c5))


Release v1.0.2

## [1.0.1](https://github.com/ajstrick81/morphe-androidtv-patches/compare/v1.0.0...v1.0.1) (2026-05-18)


### Bug Fixes

* update package-lock.json and bump Node to 22 ([899748f](https://github.com/ajstrick81/morphe-androidtv-patches/commit/899748f0a2924f27714201ce18f4a6412a2c831a))


Release v1.0.1
