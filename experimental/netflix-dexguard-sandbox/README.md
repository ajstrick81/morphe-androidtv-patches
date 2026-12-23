# Netflix DexGuard sandbox

A small smali interpreter that runs Netflix's own DexGuard code against fake Android
calls, on a PC, with no device. It was written to find out why the 13.2.3 clone crashed at
launch (`docs/analysis/netflix/2026-12_13.2.3-bringup.md`) and is kept because the same
work is needed for the next version: `CleanTamperVerdictPatch` has per-version constants.

Nothing here ships. No native code runs, and the interpreted code can't reach the network
or the real file system.

| File | What it does |
|---|---|
| `dvm.py` | The interpreter |
| `fw.py`, `fw2.py` | Fake Java/Android framework; captures any dex the app loads from memory |
| `unpack.py` | Decrypts the hidden dex files (`a-`, `b-` in the APK root) with the app's own code |
| `wrap.py` | Runs every check wrapper and works out the state constant K |
| `oracle.py` | Runs `NetflixApplication.onCreate` with clean and with failing verdicts |
| `allsites.py` | The same for all protected components: `allsites.py <part> <parts>` |

## Use

Make a work folder outside the repo (never commit its contents) and point `NF_WORK` at it:

```
base.apk        the original base APK
a-  b-          the two payload files from its root
dec/            apktool d -r output of base.apk
```

1. `python unpack.py` writes `hidden0.dex` (a class loader). Decompile it and copy the
   smali to `dec/hidden/o/`. Run it again to get `hidden1.dex` (the checks) and do the same.
2. `python wrap.py` prints the clean K for each wrapper. The first summary line should show one
   value for each kind (`class`, `context`). The stubbed native checks always fail, which
   shifts the `class` state by `0x10`; the script already takes that off. Some wrappers time
   out or hit an unsupported call; the rest are enough.
3. Put the values in `oracle.py` (`KC`, `KX`, `EXP`) and run it. The proof is that
   `onCreate` stores exactly the constants that later components compare against, and that a
   failing verdict crashes.

## Limits

- Native methods are stubs, so string decoding that goes through `liba979.so` yields
  garbage. `oracle.py` therefore recognises calls by parameter types, not by name.
- It proves what the Java side does with a verdict. It says nothing about checks that the
  native libraries run on their own.
