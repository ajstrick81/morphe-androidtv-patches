# morphe-patch-authoring: the portable Morphe patch skill

This folder holds the portable version of the patch skill this repo uses
(`.claude/skills/morphe-atv-patch/`). It packs the workflow behind every patch here into a
single file you can drop into any Morphe patch project. Use it for a different repo, a
fork, a phone-app patch set, or a fresh agent session that knows nothing about this project.

```
skills/morphe-patch-authoring/
├── README.md          ← this write-up
├── SKILL.md           ← the skill
└── references/
    └── native.md      ← loaded only for Frida-gadget / hook-.so work
```

## What it is

A **skill** is a Markdown file with a short YAML header (`name`, `description`). Claude Code
loads it when a task matches the description. The body is the playbook the agent follows.
This one covers the full loop for a Morphe (patcher 2.x) bytecode patch:

| Stage | What the skill gives the agent |
|---|---|
| **Step 0** | Fetch first, reproduce the reporter's exact title for bug reports, use a static index before grepping |
| **Triage** | Four paths: version drift, a new surface in a known app, a new app, or a native engine |
| **Drift repair** | How to re-find a broken fingerprint after an app update or R8 rename |
| **Seam discovery** | Sibling-first porting, engine classification, network-evidence-first, the four-layer map |
| **Cut-point choice** | A ranked order (ad-free variant → empty schedule → mark watched → mask) and the "zero the data, not the flow" rule |
| **Fingerprints** | Anchor on structure and SDK references R8 can't rename. Verify in smali, never jadx names |
| **Patch code** | Graceful-miss accessors, verifier-correct smali, honest descriptions, evidence logging, fail-open extensions |
| **Compatibility** | Newest-first targets, exact `versionName`, explicit form factor, experimental-until-tested |
| **Build & test** | Bundle merge, CLI, stable signing, device-health checks, the DRM/non-DRM/mid-roll test matrix |
| **Native** | Locate by shape not address, every ABI, re-arm after re-evaluation, safe and fast memory scans, host tests |
| **Done means** | A checklist the agent must satisfy before it says "works" |
| **Debugging** | Stock-first repro, no-op bisect build, check the evidence can exist, suspect the manifest |
| **Finish** | Docs, research notes, one-commit PRs, release automation, credit |

## Install it

**Claude Code, project scope** (shared with everyone on that repo):

```powershell
Copy-Item -Recurse skills\morphe-patch-authoring <other-repo>\.claude\skills\morphe-patch-authoring
```

**Claude Code, user scope** (available in every project on this machine):

```powershell
Copy-Item -Recurse skills\morphe-patch-authoring $HOME\.claude\skills\morphe-patch-authoring
```

**Other agents** (Codex, ChatGPT, Cursor rules, etc.): paste the body of `SKILL.md` into
the agent's instructions or rules file. Nothing in it depends on Claude-specific tools.

Then fill in the **Project profile** block at the bottom of `SKILL.md` (package roots,
compat file, keystore, device, adb path, release rules). Or point the agent at the doc
in that repo that already has them. The skill tells the agent that the project's own
`CLAUDE.md` / contributor docs win over the skill when they disagree.

## How it differs from the in-repo skill

The in-repo skill (`.claude/skills/morphe-atv-patch/SKILL.md`) is tied to this repo. The
portable edition:

- **Removes repo-specific paths and tools** (`scripts/seam-map/check.mjs`, `esm.sh`,
  `E:\Morphe\...`, the onn coffey address, issue numbers). They're replaced with
  placeholders in a **Project profile** block and phrased as "if the project has a drift
  checker…".
- **Folds in the hard-won rules from `docs/AGENT_PATCH_WORKFLOW.md`** that the short skill
  left out: bundle merging, stale `.mpp` traps, stable signing, CMA starvation, the DRM
  test matrix, the no-op bisect, stock-first repro, manifest dumping, region-gate inputs,
  and the ranked order of ad-removal approaches.
- **Keeps the project values as rules**: stay local, take away rather than add, honest
  descriptions, opt-in for anything beyond ad removal, credit contributors.
- **Carries the same structure and lessons**: a Step 0 (fetch, issue intake, static index),
  a native/Frida reference, a "Done means" checklist, the stacked index-0 label `VerifyError`,
  and a description that also triggers on bug-report wording ("ads came back", "crashes after
  patching").
- **Replaces the earlier, shorter `morphe-patch-authoring`** (#348). Its `custom` guard example,
  `VerifyError` hints and entitled-use rule are kept. The skill `name` is unchanged, so
  existing installs just need the folder copied over again.
- **Generalizes the form factor rule**: TV projects must set `FormFactor.TV`. Phone
  projects just need to be consistent.

The two versions should stay in step. When a lesson lands in the in-repo skill or the
workflow doc, and it isn't specific to this repo, copy it here too.

## Where each rule came from

Every rule in the skill is a mistake that has already cost time. Some origins, for context
(the skill itself states them generically):

| Rule | Learned on |
|---|---|
| `methodOrNull?.` instead of `.method` | Disney+ 26.16 and Prime Video v16 hard-failed to build when one target drifted (#167, #120, #289) |
| Empty the schedule, don't kill the callback | RTÉ v2 and Paramount+ hung on an infinite spinner when `onAdsManagerLoaded` was neutered |
| Explicit `FormFactor.TV` | Morphe Manager 2.9.0 dropped TV patches when a phone source covered the same package (#353) |
| Never use DRM as the only ad discriminator | ViX 4.52.0: the filter worked on Widevine titles and failed on an unencrypted series (#316) |
| Select the ad-free variant first | HBO Max / discovery+ `FALLBACK` stream: clean at the source, worked on first device test (#336) |
| List every region-gate input | discovery+ free tier followed the Play storefront country, not IP (#334) |
| Rule out device CMA starvation | Two separate incidents where a starved TV was misread as a broken patch |
| No-op bisect build first | One resolve-only build replaced three hook-by-hook bisect builds |
| Per-app IMA internals | MLB's `StreamRequest` impl and VOD constant differ from every other IMA app |
| Check Gradle's exit code | A failed build left the previous `.mpp` in place, and the CLI still said "Applied" |
| Patch every copy, re-arm after wake | Netflix: the ad code was re-evaluated after the TV woke and pre-rolls returned (#370/#375) |
| Locate native code by shape, not address | Prime Video v16 mid-roll kill pinned to one build's address skipped on the next two, and never ran on arm64 (#386) |
| Safe memory scans | Fire OS 7: a range turned unreadable between listing and scanning and crashed the app (#317) |
| ExternalLabel for shared index-0 hooks | Tubi: two patches with internal labels on one method crashed at launch with `VerifyError` |
| Reproduce the reporter's exact title | Pluto v17 (#298/#300): the reporter's movie showed ad formats the test titles never had |
| Fetch before patching | Peacock: a re-anchor PR duplicated a fix already on `origin/main` (#229) |
| Verify in smali, not jadx | jadx-invented names don't exist in the bytecode (Paresh `morphe-ai` methodology) |

## Limits

- It's a **workflow**, not a tool. It assumes Morphe patcher 2.x, the Morphe CLI,
  apktool/jadx, adb and a real test device. It doesn't install any of them.
- Patches work **inside the app only**. Nothing in this workflow reaches TV-level ACR,
  voice capture or the OS's own network traffic, and write-ups shouldn't imply it does.
- Live, server-stitched ads usually can't be removed client-side. The skill steers to
  masking them, or leaving them and saying so, rather than pretending otherwise.

## Licence

Part of `ajstrick81/morphe-androidtv-patches` (GPL-3.0). Reuse and adapt it freely under
those terms. Credit is appreciated.
