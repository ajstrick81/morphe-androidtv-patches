# Lessons from the receiver port

Field notes from building the AndroidMediaShell receiver hook (2026-11-30). Ordered by how much
time each one cost.

1. **`.locals`, never `.registers`, in smali methods with `this`.** `.registers N` counts the
   parameter registers *inside* N, so `p0` aliases an upper `vN` and a later log block silently
   clobbers `this` → ART rejects the whole method (`VerifyError` swallowed by the caller's
   `try/catch` → no hook, no crash, no clue). Burned us twice on the same day. With `.locals`,
   params sit *above* the numbering and the trap disappears.

2. **The JVM-level catch is a fault amplifier, not a safety net.** Our registry hook's error
   handler originally `return`ed *before* the original `HashMap.put(sessionId, holder)` — on any
   hook exception the receiver would lose the session registration. Every injected call site must
   let the *original* code continue after logging (fall through, `goto :resume_put`).

3. **The real `evaluateJavaScript` callback override is `handleJavaScriptResult`.** Chromium's
   `JavaScriptCallback` here exposes `handleJavaScriptResult(...)`; overriding `onResult` instead
   builds fine and dies at runtime with `AbstractMethodError` (process-level, takes the shell
   down with it).

4. **The callback result arrives JSON-encoded — with quotes.** The probe's plain JS string
   `hook:OK` reaches Java as `"hook:OK"` (quotes included). Compare with
   `indexOf("hook:OK") >= 0`, not `startsWith` — the pending line (`"hook:pending host=…"`) and
   the OK line otherwise never match and any streak/state logic silently does nothing.

5. **Stage the APK preserving each entry's original compression.** Re-writing *all* entries as
   deflate turned 706 `STORED` Chromium assets (`cast_shell.pak`, `icudtl.dat`,
   `stored-locales/*`) into deflate: the APK dropped from ~106 MB to ~58 MB and diverged from the
   layout the device was happy with. Copy per-entry compress types in the staging script; only
   `classes.dex` (replace) and `resources.arsc` (must stay `STORED`) get special handling.

6. **Set the "already started" flag only after init actually succeeds.** `sput-boolean 0x1`
   *before* building/arming the `Handler` left the module permanently dead after one failed init
   (idempotence guard blocks every future retry until reboot). On error, reset the flag so the
   next `start()` retries. Related: with two receivers/loops sharing one dex, a *shared* register
   file plus a re-sized method silently regressed the parameter convention — verify every class
   after any register count change.

7. **Two phones casting make one WebContents, not two.** The receiver resolves both controllers
   into the same YouTube TV session/page; ad handling is unaffected, but don't expect
   `addWebContents` twice unless genuinely different cast sources hit the shell.

8. **Observability is a feature, not a side effect.** A per-eval log line at 1.5 s is 57k lines/h
   that buries everything else in a rotating buffer; log state *changes* only, and slow the probe
   loop down once the payload reports stable (1.5 s → 10 s after 40 consecutive `hook:OK`).
   Verify both the initial hook line and the quiet steady state when testing.
