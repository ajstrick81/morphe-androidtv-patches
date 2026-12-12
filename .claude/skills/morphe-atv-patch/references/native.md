# Native ad-kill work (Frida gadget, libpvhook, any `.so`)

Two apps ship native engines. Their ad logic is **server-pushed** (Netflix appboot JS compiled in
V8 at runtime; Prime Video's `.so.br` ad pipeline), so it drifts with every app *and* server
release. The Kotlin drift checker can't see any of it.

| App | Engine | Source | Host test (CI) |
|---|---|---|---|
| Netflix | Frida gadget (`libgadget.so` 17.x default; `libgadget-16.2.1.so` for the opt-in "legacy engine", TVs whose 32-bit linker crashes under 17.x, #241/#317) running `patches/src/main/resources/netflix/native/killads.js` | `killads.js` | `node testing/test_killads_scheduler.js`, `node testing/test_killads_rearm.js`, `node --test testing/test_snapshot_scanner.cjs` |
| Prime Video | `libpvhook.so` (GOT hook + inline patch of `libignite`), built by CI with the NDK | `experimental/primevideo-libignite-native/jni/` (**production source** despite the path) | `g++ -std=c++17 test_remote_strip.cpp remote_strip.cpp -o t && ./t`, plus `test_adbreak_locate.cpp` |

Both `libgadget*.so` files must stay committed: they ship in the bundle.

Design references: `docs/NETFLIX_ATV_SYSTEM_DESIGN.md`, `docs/NETFLIX_FIRE_OS_SCANNER.md`,
`docs/PRIME_VIDEO_ATV_SYSTEM_DESIGN.md`.

## Rules

1. **Finish the analysis before the first build.** A native pass (cmake/NDK → gradle → CLI →
   install → logcat) takes minutes. Verify the core assumption ("where does this data live?") with
   Ghidra/r2 or earlier device logs first. If it's still unproven, put diagnostics in the *same*
   build. One build, one install, one verification pass.
2. **Locate by shape at runtime, never by a pinned address.** The v16 mid-roll kill was pinned to
   6.24.7 armeabi-v7a's address, so it silently skipped on 6.24.13 and 6.24.15, and arm64 never
   had it. `libpvhook` now finds the parser by shape on both ABIs and **patches only when exactly
   one candidate passes** (#386). Zero or several candidates → do nothing and log it.
3. **Handle both ABIs, and be honest about which you tested.** The onn coffey is 32-bit userspace
   only (`abilist = armeabi-v7a,armeabi`): it always loads the v7a slice, so an onn pass says
   nothing about arm64, where a v7a-only hook fails with no error at all. arm64 needs other
   hardware (Shield, Chromecast/Google TV Streamer, a TV with Google TV built in) or an outside
   tester. Say "arm64 unverified" in the target comment until someone confirms it, and credit them.
4. **Code gets re-evaluated: re-arm.** The patched code can be reloaded after the TV wakes or the
   player bundle is re-evaluated, and there can be more than one copy. Netflix #370/#375: patch
   **every** copy found, watch patched copies with a periodic read-only check, re-apply after a
   wake gap or when patched bytes change, and run a follow-up sweep for later copies. Leave
   incomplete copies untouched until whole.
5. **Scan safely.** Memory can change under you: on Fire OS 7 a range listed `rw-` by
   `enumerateRanges` turned `---` before `Memory.scanSync` reached it, and Frida's fault recovery
   crashed the app (#317). Route scans through a helper that checks readability. Frida 16.2.1
   makes `Memory.scan*` read-only, so you can't wrap them; call your own helper instead.
   `scanSync` inside an `eval` callback hangs; direct reads are safe.
6. **Speed is part of correctness.** The kill must land before the app prefetches ads. A
   per-scan `findRangeByAddress` guard moved Netflix MASTER from +8.6 s to +59 s, and users saw
   pre-rolls. Measure landing time against the released baseline on every scan change; a fix that
   slows the kill brings pre-rolls back for everyone.
7. **Read ELFs by program headers, not flat offsets.** Load the `.so` by phdrs in r2/Ghidra.
   Compute virtual address from file offset per segment (on Netflix 13.x the exec segment is
   `vaddr = fileoff + 0x1000`). Flat-disassembling carved bytes gave wrong worker addresses for
   three sessions.
8. **Add a host test with every native change**, and wire it into `.github/workflows/ci.yml`.
   The device can't run your edge cases; the host test can.
9. **Log decisions under a stable tag** (Netflix: `KILL`; markers like `PATCH MASTERw`, `<<<DRIFT`,
   `REARM`). Netflix and other DRM players render a **secure surface: `screencap` is blank**, so
   Adam has to watch the screen while you read logcat.

## Re-pointing after an app update

Treat a version bump as "the injection point moved" until proven otherwise:

1. Re-check the loader / injection anchor (PV loader access flags; Netflix eval entry and its V8
   version). Same V8 build family usually means the ABI carries over unchanged: a re-point, not a
   re-solve.
2. Re-resolve addresses with the resolver or shape search, never by editing a hard-coded address.
3. Runtime JS anchors (`getAds`, `getAdMetadata`, `adBreakHydrator`) aren't in the `.so`; the JS is
   compressed until V8 loads it. Re-anchoring needs an on-device memory dump of the drifted body
   (the #166 method), not static analysis.
4. Trust the on-device oracle (KILL markers, drift markers), not "Applied".
