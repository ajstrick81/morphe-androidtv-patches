#!/usr/bin/env python3
"""Check that the README "Patch status" table agrees with the patches' targets.

    python3 scripts/check_targets.py

Compares every version in the table's "Version to patch" column with the
AppTarget entries in patches/src/main/kotlin. Fails when:
- the README lists a version the patches don't target;
- the README and the code disagree on whether a listed version is experimental;
- an app has targets but no README row, or a row but no targets.

A target that is missing from the README is not a failure: older fallbacks are
left out on purpose, and a new experimental build can stay off the README until
it is verified. Unlisted experimental targets are printed as a NOTE so they
aren't forgotten.

In the README, write experimental versions in one of two ways:
    `2.0` ⚠️ experimental · `1.0`         marks 2.0 only
    `1.0` · ⚠️ experimental: `2.0` · `3.0`  marks every version after the colon

Exits non-zero and prints one line per problem. Stdlib only, no network.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
README = os.path.join(ROOT, "README.md")
KOTLIN = os.path.join(ROOT, "patches", "src", "main", "kotlin")

# README row anchor -> Android package name. Add a line here for a new app.
PACKAGES = {
    "disney": "com.disney.disneyplus",
    "prime-video": "com.amazon.amazonvideo.livingroom",
    "netflix": "com.netflix.ninja",
    "hbo-max": "com.wbd.hbomax",
    "peacock": "com.peacocktv.peacockandroid",
    "tubi": "com.tubitv",
    "vix": "com.univision.prendetv",
    "pluto-tv": "tv.pluto.android",
    "paramount": "com.cbs.ott",
    "twitch": "tv.twitch.android.app",
    "espn": "com.espn.score_center",
    "rte-player": "com.twentyfouri.tvbridge.rte",
    "raiplay": "it.rainet.androidtv",
    "mediaset-infinity": "it.mediaset.infinitytv",
    "mediaset-infinity-espana-tv": "tv.accedo.mitele_xdk",
    "xumo-play": "com.xumo.xumo.tv",
    "discovery-plus": "com.discovery.dplay",
    "joyn": "de.prosiebensat1digital.seventv",
    "fawesome": "com.future.moviesByFawesomeAndroidTV",
    "f1-tv": "com.formulaone.production",
    "youtube-tv": "com.google.android.youtube.tvunplugged",
    "youtube": "com.google.android.youtube.tv",
    "bbc-iplayer": "bbc.iplayer.android",
    "xbox-fire-tv": "gamepass.fire.tv",
}

# A string literal, or a comment. Strings come first so "https://" survives.
TOKEN_RE = re.compile(r'"(?:\\.|[^"\\\n])*"|//[^\n]*|/\*.*?\*/', re.DOTALL)
ROW_RE = re.compile(r"\]\(#([\w-]+)\)")


def strip_comments(source):
    return TOKEN_RE.sub(
        lambda m: m.group(0) if m.group(0).startswith('"') else " ", source)


def calls(source, name):
    """Yield the argument text of every `name(...)` call in comment-free code."""
    for m in re.finditer(r"(?<![\w.])%s\s*\(" % name, source):
        depth, i = 1, m.end()
        while i < len(source) and depth:
            if source[i] == '"':
                i = TOKEN_RE.match(source, i).end()
                continue
            depth += {"(": 1, ")": -1}.get(source[i], 0)
            i += 1
        yield source[m.end():i - 1]


def parse_targets(source, where, problems):
    """Return [(package, version, experimental)] from one Kotlin source file."""
    out = []
    for body in calls(strip_comments(source), "Compatibility"):
        package = re.search(r'\bpackageName\s*=\s*"([^"]+)"', body)
        targets = list(calls(body, "AppTarget"))
        if not targets:
            continue
        if not package:
            problems.append("%s: Compatibility has no literal packageName" % where)
            continue
        for args in targets:
            version = re.match(r'\s*(?:version\s*=\s*)?"([^"]+)"', args)
            if not version:
                problems.append("%s: AppTarget has no literal version: %s"
                                % (where, " ".join(args.split())))
                continue
            experimental = re.search(r"\bisExperimental\s*=\s*true\b", args)
            out.append((package.group(1), version.group(1), bool(experimental)))
    return out


def code_targets(problems):
    """Return {package: {version: experimental}} for the whole patch tree.

    Several patches can target one version. It counts as experimental only if
    all of them say so, which is also how Morphe Manager treats sources.
    """
    out = {}
    for dirpath, _, filenames in os.walk(KOTLIN):
        for name in sorted(filenames):
            if not name.endswith(".kt"):
                continue
            path = os.path.join(dirpath, name)
            with open(path, encoding="utf-8") as f:
                source = f.read()
            where = os.path.relpath(path, ROOT).replace(os.sep, "/")
            for package, version, exp in parse_targets(source, where, problems):
                versions = out.setdefault(package, {})
                versions[version] = versions.get(version, True) and exp
    return out


def parse_versions(cell):
    """Return {version: experimental} from one "Version to patch" cell."""
    out, rest = {}, False
    for part in cell.split(" · "):
        rest = rest or "experimental:" in part
        for version in re.findall(r"`([^`]+)`", part):
            out[version] = rest or "experimental" in part
    return out


def readme_rows(text):
    """Return [(line number, anchor, {version: experimental})]."""
    rows, column = [], None
    for number, line in enumerate(text.splitlines(), 1):
        if not line.startswith("|"):
            column = None
            continue
        cells = [c.strip() for c in line.strip().strip("|").split("|")]
        if "Version to patch" in cells:
            column = cells.index("Version to patch")
            continue
        anchor = ROW_RE.search(cells[0])
        if column is not None and anchor and len(cells) > column:
            rows.append((number, anchor.group(1), parse_versions(cells[column])))
    return rows


def label(experimental):
    return "experimental" if experimental else "stable"


def compare(rows, code, packages=PACKAGES):
    """Return (problems, notes)."""
    problems, notes, seen = [], [], set()
    if not rows:
        problems.append("README.md: no rows found in the patch status table")
    for number, anchor, listed in rows:
        where = "README.md:%d (%s)" % (number, anchor)
        package = packages.get(anchor)
        if package is None:
            problems.append("%s: unknown app; add its package to PACKAGES in "
                            "scripts/check_targets.py" % where)
            continue
        seen.add(package)
        targets = code.get(package)
        if targets is None:
            problems.append("%s: no patch targets %s" % (where, package))
            continue
        if not listed:
            problems.append("%s: row lists no version" % where)
        for version, experimental in listed.items():
            if version not in targets:
                problems.append("%s: %s is not a target in the code"
                                % (where, version))
            elif targets[version] != experimental:
                problems.append("%s: %s is %s in the README but %s in the code"
                                % (where, version, label(experimental),
                                   label(targets[version])))
        for version, experimental in targets.items():
            if experimental and version not in listed:
                notes.append("%s: experimental target %s is not in the README"
                             % (where, version))
    for package in sorted(set(code) - seen):
        problems.append("README.md: no patch status row for %s" % package)
    return problems, notes


def main():
    problems = []
    code = code_targets(problems)
    with open(README, encoding="utf-8") as f:
        rows = readme_rows(f.read())
    found, notes = compare(rows, code)
    problems += found
    for n in notes:
        print("NOTE %s" % n)
    for p in problems:
        print("FAIL %s" % p)
    if problems:
        print("\n%d problem(s)" % len(problems))
        return 1
    print("OK: %d README rows match the patch targets" % len(rows))
    return 0


if __name__ == "__main__":
    sys.exit(main())
