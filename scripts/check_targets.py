#!/usr/bin/env python3
"""Check that the README "Patch status" table agrees with the patches' targets.

    python3 scripts/check_targets.py

Compares every version button (<kbd>...</kbd>) in the README's "Patch status"
section, in both the app cards and the tables, with the AppTarget entries in
patches/src/main/kotlin. Fails when:
- the README lists a version the patches don't target;
- the README and the code disagree on whether a listed version is experimental;
- a shortened README version fits no target, or more than one;
- an app has targets but no README row, or a row but no targets.

A target that is missing from the README is not a failure: older fallbacks are
left out on purpose, and a new experimental build can stay off the README until
it is verified. Experimental targets without a version button are printed as a
NOTE so they aren't forgotten; the README text may still mention them.

In the README:
- mark each experimental version with its own warning sign. In a table:
      <kbd>2.0</kbd> ⚠️ · <kbd>1.0</kbd>     marks 2.0 only
  In a card, start the small print under the button with it: <sub>⚠️ exp ...
- a version may be shortened, as long as it fits one target:
      6.23.23          for  6.23.23+v15.5.0.70-armv7a
      13.0.1 (25028)   for  13.0.1 build 25028
      1.0.1 (101)      for  1.0.1  (version code in brackets)

Exits non-zero and prints one line per problem. Stdlib only, no network.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
README = os.path.join(ROOT, "README.md")
KOTLIN = os.path.join(ROOT, "patches", "src", "main", "kotlin")

# README anchor -> Android package name. Add a line here for a new app.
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
}

# A string literal, or a comment. Strings come first so "https://" survives.
TOKEN_RE = re.compile(r'"(?:\\.|[^"\\\n])*"|//[^\n]*|/\*.*?\*/', re.DOTALL)
ROW_RE = re.compile(r"\]\(#([\w-]+)\)")
CARD_RE = re.compile(r'<td\b.*?</td>', re.DOTALL)
CARD_APP_RE = re.compile(r'<a href="#([\w-]+)"><b>')
KBD_RE = re.compile(r"<kbd>([^<]+)</kbd>")
SECTION_RE = re.compile(r"^## [^\n]*Patch status\s*$.*?(?=^## |\Z)",
                        re.DOTALL | re.MULTILINE)
WARNING = "\u26a0"  # the sign without its emoji variation selector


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


def parse_versions(row):
    """Return {version: experimental} from one table row (or cell)."""
    out = {}
    for part in re.split(r" · |\|", row):
        for version in KBD_RE.findall(part):
            out[version.strip()] = WARNING in part
    return out


def parse_card(card):
    """Return {version: experimental} from one <td> app card."""
    experimental = re.search(r"</kbd>.*?<sub>\s*" + WARNING, card, re.DOTALL)
    return {v.strip(): bool(experimental) for v in KBD_RE.findall(card)}


def readme_rows(text):
    """Return [(line number, anchor, {version: experimental})]."""
    section = SECTION_RE.search(text)
    if not section:
        return []
    first = text.count("\n", 0, section.start()) + 1
    body, rows = section.group(0), []
    for card in CARD_RE.finditer(body):
        app = CARD_APP_RE.search(card.group(0))
        if app:
            number = first + body.count("\n", 0, card.start() + app.start())
            rows.append((number, app.group(1), parse_card(card.group(0))))
    for number, line in enumerate(body.splitlines(), first):
        if line.startswith("|"):
            app = ROW_RE.search(line.strip().strip("|").split("|")[0])
            if app:
                rows.append((number, app.group(1), parse_versions(line)))
    return rows


def resolve(version, targets):
    """Return the targets a README version can mean: one, or it's a problem."""
    if version in targets:
        return [version]
    coded = re.fullmatch(r"(.+?) \((\d+)\)", version)
    if coded:
        build = "%s build %s" % coded.groups()
        return [t for t in (build, coded.group(1)) if t in targets][:1]
    # Only at a separator, so 1.0 never stands for 1.0.1.
    return [t for t in targets if re.match(re.escape(version) + r"[-+ ]", t)]


def label(experimental):
    return "experimental" if experimental else "stable"


def compare(rows, code, packages=PACKAGES):
    """Return (problems, notes)."""
    problems, notes, seen = [], [], set()
    if not rows:
        problems.append("README.md: no apps found in the patch status section")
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
        found = set()
        for version, experimental in listed.items():
            matches = resolve(version, targets)
            found.update(matches)
            if not matches:
                problems.append("%s: %s is not a target in the code"
                                % (where, version))
            elif len(matches) > 1:
                problems.append("%s: %s could mean %s; write it in full"
                                % (where, version, " or ".join(matches)))
            elif targets[matches[0]] != experimental:
                problems.append("%s: %s is %s in the README but %s in the code"
                                % (where, version, label(experimental),
                                   label(targets[matches[0]])))
        for version, experimental in targets.items():
            if experimental and version not in found:
                notes.append("%s: experimental target %s has no version button in the README"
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
    print("OK: %d README apps match the patch targets" % len(rows))
    return 0


if __name__ == "__main__":
    sys.exit(main())
