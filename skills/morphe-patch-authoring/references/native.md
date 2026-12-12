# Native ad-kill work (Frida gadget scripts, hook `.so` libraries)

Some apps keep their ad logic out of reach of bytecode: in a native player library, or in JS
compiled by an embedded VM (V8, QuickJS) at runtime. Morphe can still ship a fix: inject a hook
library (`System.loadLibrary` from a patched entry point) or a Frida gadget plus a script as
resources. That's not a wall, it's a different toolchain. These rules come from shipping both
kinds.

Server-pushed ad logic drifts with every app **and** server release, and a Kotlin drift checker
can't see any of it. Plan for drift from day one.

## Rules

1. **Finish the analysis before the first build.** A native pass (NDK build → patch bundle →
   CLI → install → logcat) takes minutes. Verify the core assumption ("where does this data
   live?") with Ghidra/r2 or earlier device logs first. If it's still unproven, put diagnostics
   in the *same* build. One build, one install, one verification pass.
2. **Locate by shape at runtime, never by a pinned address.** A hook pinned to one build's
   address silently skips on the next build and on the other ABI. Search for the function by its
   instruction shape or the data it references, and **patch only when exactly one candidate
   passes**. Zero or several candidates → do nothing and log it.
3. **Handle every ABI you ship, and be honest about which you tested.** A 32-bit-only device
   (`ro.product.cpu.abilist = armeabi-v7a,armeabi`) always loads the v7a slice, so a pass there
   says nothing about arm64, where a v7a-only hook fails with no error at all. State untested ABIs
   in the target comment until someone confirms them, and credit outside testers.
4. **Code gets re-evaluated: re-arm.** Patched code can be reloaded after the device wakes or the
   player bundle is re-evaluated, and there can be more than one copy. Patch **every** copy found,
   watch patched copies with a periodic read-only check, re-apply after a wake gap or when patched
   bytes change, and sweep for later copies for a while after the first kill lands. Leave
   incomplete copies untouched until whole.
5. **Scan safely.** Memory can change under you: a range listed readable by
   `Process.enumerateRanges` can turn `---` before `Memory.scanSync` reaches it, and Frida's fault
   recovery can crash the app. Route scans through a helper that checks readability against a
   cached range snapshot. Some Frida versions make `Memory.scan*` read-only, so you can't wrap
   them; call your own helper. Avoid `scanSync` inside a callback the app is blocked on; direct
   reads are safer.
6. **Speed is part of correctness.** The kill must land before the app prefetches ads. A
   per-scan safety guard that made the kill land 50 s later brought pre-rolls back. Measure
   landing time against the released baseline on every scan change.
7. **Pin the engine version per device class.** Newer Frida gadgets can crash on some older
   32-bit linkers. Ship an opt-in "legacy engine" variant rather than downgrading everyone.
8. **Read ELFs by program headers, not flat offsets.** Load the `.so` by phdrs in r2/Ghidra and
   compute virtual addresses per segment (e.g. exec `vaddr = fileoff + 0x1000`). Flat-disassembling
   carved bytes gives wrong addresses that look plausible.
9. **Add a host test with every native change** (a `g++` or `node` test of the matcher, scanner
   and scheduler logic) and run it in CI. The device can't run your edge cases; the host test can.
10. **Log decisions under a stable tag** (patched, skipped, drift, re-armed). DRM players render
    a **secure surface: `screencap` is blank**, so a human has to watch the screen while you read
    logcat.

## Re-pointing after an app update

Treat a version bump as "the injection point moved" until proven otherwise:

1. Re-check the loader / injection anchor first.
2. Check the embedded VM version (e.g. V8). Same build family usually means object layouts carry
   over unchanged: a re-point, not a re-solve.
3. Re-resolve addresses with the resolver or shape search, never by hand-editing a hard-coded
   address.
4. Runtime JS anchors aren't in the `.so` when the app's JS is compressed until load.
   Re-anchoring them needs an on-device memory dump of the drifted body, not static analysis.
5. Trust the on-device oracle (your log markers), not "Applied".
