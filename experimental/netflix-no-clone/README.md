# Netflix's start-up check, run off the TV

`startup_emu.py` runs `nativeGibbonStartup` from Netflix's own `libnetflix.so` in a CPU emulator
([Unicorn](https://www.unicorn-engine.org/)) with a fake JNI. You choose the certificate Android
"returns", and it reports whether the function goes on to start the engine.

What it is for: checking, without a TV, that a certificate passes the check described in
[the write-up](../../docs/analysis/netflix/2026-12_running-without-the-clone.md). What it is not:
a launch test. It stops at the call that starts the engine.

## Running it

Needs `unicorn` and `pyelftools`. `libnetflix.so` comes from your own copy of the app (never commit
it), and the certificate is a DER file.

```
python3 startup_emu.py libnetflix.so cert.der <thumb|arm> <function> <engine start> <reject path> <globals>
```

| Build | Mode | Function | Engine start | Reject path | Globals |
|---|---|---|---|---|---|
| 13.0.1 25028 | `arm` | `0xea4920` | `0xe98af4` | `0xea4a34` | `0x5468230` |
| 13.2.2 27249 | `thumb` | `0xcccd4` | `0xc3100` | `0xccd86` | `0x1d82f0` |

## Results (2026-12-24)

| Build | Certificate from a Morphe-signed APK | Netflix's certificate |
|---|---|---|
| 13.0.1 25028 | rejected, engine never started | starts the engine |
| 13.2.2 27249 | rejected, engine never started | starts the engine |

Both ask `getPackageInfo("com.netflix.ninja", 0x40)` once. 13.2.3 and later ship the library
encrypted, so this can't run on them.
