#!/usr/bin/env python3
"""Line up logcat ad-break signals against hand-noted break times.

Input is a folder written by testing/scripts/live-capture.sh:
  <dir>/logcat/logcat-*.log   logcat -v time (device clock)
  <dir>/marks.txt             "YYYY-MM-DD HH:MM:SS | device MM-DD HH:MM:SS | start|end [note]"
  <dir>/capture-events.log    has "clock ... offset_s=" lines (PC minus device seconds)

Modes:
  report    (default) known-signal timeline + per-break table + per-signal hit/lead stats
  discover  rank every (tag, message template) by how much more often it shows up
            around break edges than elsewhere: finds signals nobody knew about yet
  timeline  print the collapsed known-signal timeline only

Usage:
  python -I testing/scripts/live-break-analyze.py "<dir>" [report|discover|timeline]
         [--pre 90] [--post 20] [--out report.md]

Marks may also be written by hand; the device column is optional. Lines whose
kind isn't start/end are kept as notes.
"""
import argparse
import glob
import os
import re
import statistics
import sys
from collections import Counter, defaultdict
from datetime import datetime, timedelta

LINE_RE = re.compile(r"^(\d\d-\d\d \d\d:\d\d:\d\d\.\d{3}) ([VDIWEF])/([^(]*?)\s*\(\s*(\d+)\):\s?(.*)$")

# Known candidate signals. Each is (name, regex over "tag: message").
# Prime Video entries come from the VOD v16 captures (memory notes
# primevideo-v16-native-ad-move, onn-update-2026-12-01-and-pv-next); the
# generic ones cover DAI / SCTE / IMA style players.
SIGNALS = [
    # Our own hook: proves the regolith/SGAI path saw (and emptied) a break.
    ("pv.PVKILL", r"PVNativeHook: PVKILL"),
    ("pv.inline", r"PVNativeHook: inline:"),
    # Codec / surface boundary: the ad and content are separate encodes.
    ("codec.discard_prev_gen", r"Discard frames from previous generation"),
    ("codec.video_res_change", r"VideoResolutionChange|res chg|resolution change"),
    ("codec.crop", r"\bcrop\b"),
    ("codec.surface_generation", r"setting surface generation"),
    ("codec.flush", r"(?i)\bflush(ing|ed)?\b.*(codec|decoder)|(codec|decoder).*\bflush"),
    ("codec.secure_decoder_new", r"(?i)c2\.amlogic\.[a-z0-9]+\.decoder.*(creat|alloc|start)"),
    # PV live (NBA 2026-12-11 break #1): per-ad metadata line from the Megablast ad
    # client, frame-rate switch (amlv4l vf duration 0x640=60fps content -> 0xc80=30fps ad),
    # the stitch boundary's small backwards time jump, and the ad period's TTML layout.
    # Kernel decoder frame-rate switch, the cleanest edge pair seen so far on PV NBA:
    # game = 60 fps (duration 1600), ads = 30 fps (3200). Content-dependent.
    ("fps.60to30_ad_start", r"decoder duration change old: 1600 new: 3200"),
    ("fps.30to60_ad_end", r"decoder duration change old: 3200 new: 1600"),
    ("pv.interactive_video_ad", r"\[InteractiveVideoAd\]"),
    ("codec.vf_duration", r"amlv4l.*set vf duration"),
    ("codec.time_jump_back", r"content time jumped \d+ ms backwards"),
    ("pv.ttml_layout", r"ttml_parser\] Failed to parse layout"),
    # Beacon bursts: VOD ad start fired ~27 metric uploads in 2 s.
    ("pv.metrics_upload", r"Successfully uploaded metrics"),
    # Ad / break words in the app's own logs (MegablastLog mirrors the WASM ad client).
    ("app.megablast_ad", r"(?i)Megablast.*\b(ad|ads|adbreak|ad break|break|pod|cue|cuepoint|sgai|ssai|regolith|vmap|vast|insertion|chaptering)\b"),
    ("app.ad_words", r"(?i)\b(adbreak|ad_break|ad break|adpod|ad pod|admarker|adMarkerId|adMetadata|getVideoAds|regolith|AdBreakManager|Live ads)\b"),
    ("app.scte", r"(?i)scte|splice_insert|splice info|EXT-X-DATERANGE|EXT-X-CUE|cue-out|cue-in|emsg|eventstream"),
    ("app.ima", r"(?i)\bAD_BREAK_(STARTED|ENDED)|AdEvent|onAdBreak|StreamManager"),
    ("app.xray_live", r"(?i)liveExplore|x-?ray"),
    # Audio path changes (ads often differ in channel layout / loudness / codec).
    ("audio.format_change", r"(?i)(audio|aml_audio|audio_hw).*(format|channel|sample ?rate|codec).*(chang|switch|differ)"),
    ("audio.track_new", r"(?i)AudioTrack.*(creat|new|start)|createTrack"),
]
BURST_SIGNALS = {"pv.metrics_upload": (3.0, 8)}   # name -> (window s, min count) to count as a burst
COLLAPSE_S = 3.0   # merge repeats of the same signal closer than this


def parse_args():
    ap = argparse.ArgumentParser()
    ap.add_argument("dir")
    ap.add_argument("mode", nargs="?", default="report", choices=["report", "discover", "timeline"])
    ap.add_argument("--pre", type=float, default=90.0, help="seconds before a mark to search")
    ap.add_argument("--post", type=float, default=20.0, help="seconds after a mark to search")
    ap.add_argument("--year", type=int, default=None)
    ap.add_argument("--out", default=None, help="also write the output to this file")
    ap.add_argument("--top", type=int, default=60)
    ap.add_argument("--marks", default=None, help="marks file to use instead of <dir>/marks.txt")
    return ap.parse_args()


def read_offset(d):
    p = os.path.join(d, "capture-events.log")
    offs = []
    if os.path.exists(p):
        for ln in open(p, encoding="utf-8", errors="replace"):
            m = re.search(r"offset_s=(-?[\d.]+)", ln)
            if m:
                offs.append(float(m.group(1)))
    return statistics.median(offs) if offs else 0.0


def read_marks(d, offset_s, path=None):
    """Return [(device_time, kind, note)]. PC times are shifted onto the device clock."""
    p = path or os.path.join(d, "marks.txt")
    out = []
    if not os.path.exists(p):
        return out
    for ln in open(p, encoding="utf-8-sig", errors="replace"):
        ln = ln.strip()
        if not ln or ln.startswith("#"):
            continue
        parts = [x.strip() for x in ln.split("|")]
        try:
            pc = datetime.strptime(parts[0][:19], "%Y-%m-%d %H:%M:%S")
        except ValueError:
            continue
        text = parts[-1] if len(parts) > 1 else ""
        kind = text.split()[0].lower() if text else "note"
        if kind not in ("start", "end"):
            kind = "note"
        out.append((pc - timedelta(seconds=offset_s), kind, text))
    return sorted(out)


def iter_lines(d, year):
    files = sorted(glob.glob(os.path.join(d, "logcat", "*.log")))
    seen = set()
    for f in files:
        for raw in open(f, encoding="utf-8", errors="replace"):
            m = LINE_RE.match(raw.rstrip("\n"))
            if not m:
                continue
            key = raw  # reconnect overlap -> exact duplicate lines
            if key in seen:
                continue
            seen.add(key)
            if len(seen) > 400000:
                seen.clear()
            ts = datetime.strptime(f"{year}-{m.group(1)}", "%Y-%m-%d %H:%M:%S.%f")
            yield ts, m.group(2), m.group(3).strip(), int(m.group(4)), m.group(5)


def template(tag, msg):
    t = re.sub(r"0x[0-9a-fA-F]+", "#", msg)
    t = re.sub(r"\b[0-9a-f]{8,}\b", "#", t)
    t = re.sub(r"\d+(\.\d+)?", "#", t)
    t = re.sub(r"https?://\S+", "<url>", t)
    return f"{tag}: {t[:140]}"


def collect(args):
    year = args.year or datetime.now().year
    sig_re = [(n, re.compile(r)) for n, r in SIGNALS]
    events = defaultdict(list)   # signal -> [(ts, sample line)]
    lines = []                   # (ts, template) for discover mode
    first = last = None
    for ts, lvl, tag, pid, msg in iter_lines(args.dir, year):
        first = first or ts
        last = ts
        s = f"{tag}: {msg}"
        for n, rx in sig_re:
            if rx.search(s):
                events[n].append((ts, s[:220]))
        if args.mode == "discover":
            lines.append((ts, template(tag, msg)))
    return events, lines, first, last


def collapse(evts, name):
    """Merge repeats into clusters [(start_ts, count, sample)]; burst signals keep only bursts."""
    out = []
    for ts, s in evts:
        if out and (ts - out[-1][3]).total_seconds() <= COLLAPSE_S:
            st, c, smp, _ = out[-1]
            out[-1] = (st, c + 1, smp, ts)
        else:
            out.append((ts, 1, s, ts))
    if name in BURST_SIGNALS:
        _, mn = BURST_SIGNALS[name]
        out = [o for o in out if o[1] >= mn]
    return [(st, c, smp) for st, c, smp, _ in out]


def fmt(ts):
    return ts.strftime("%H:%M:%S.%f")[:-3]


def report(args, events, marks, first, last, emit):
    clusters = {n: collapse(e, n) for n, e in events.items()}
    emit(f"# Live break analysis: {args.dir}\n")
    emit(f"Log span (device clock): {fmt(first) if first else '-'} -> {fmt(last) if last else '-'}; "
         f"marks: {sum(1 for m in marks if m[1]=='start')} starts, {sum(1 for m in marks if m[1]=='end')} ends\n")
    emit("## Signal totals\n")
    emit("| signal | raw lines | clusters |\n|---|---|---|")
    for n, _ in SIGNALS:
        emit(f"| {n} | {len(events.get(n, []))} | {len(clusters.get(n, []))} |")
    emit("")
    if args.mode == "timeline" or not marks:
        emit("## Timeline (collapsed)\n")
        allc = sorted((st, n, c, smp) for n, cl in clusters.items() for st, c, smp in cl)
        for st, n, c, smp in allc:
            emit(f"- {fmt(st)} {n} ×{c}: `{smp[:160]}`")
        return
    emit("## Per break edge\n")
    stats = defaultdict(lambda: {"start": [], "end": []})
    for mt, kind, note in marks:
        if kind == "note":
            continue
        emit(f"### {kind.upper()} {fmt(mt)} — {note}\n")
        lo, hi = mt - timedelta(seconds=args.pre), mt + timedelta(seconds=args.post)
        near = sorted((st, n, c, smp) for n, cl in clusters.items() for st, c, smp in cl if lo <= st <= hi)
        for st, n, c, smp in near:
            emit(f"- {(st - mt).total_seconds():+7.1f}s {n} ×{c}: `{smp[:150]}`")
        if not near:
            emit("- (no known signal in window)")
        emit("")
        for n, cl in clusters.items():
            hits = [(st - mt).total_seconds() for st, _, _ in cl if lo <= st <= hi]
            if hits:
                stats[n][kind].append(min(hits, key=abs))
    n_start = sum(1 for m in marks if m[1] == "start")
    n_end = sum(1 for m in marks if m[1] == "end")
    edges = [m[0] for m in marks if m[1] != "note"]
    emit("## Signal reliability\n")
    emit("Offset = signal time minus your mark (negative = signal came first). "
         "Strays = clusters more than pre/post away from every mark.\n")
    emit("| signal | starts hit | median offset @start | ends hit | median offset @end | strays |\n|---|---|---|---|---|---|")
    for n, _ in SIGNALS:
        cl = clusters.get(n, [])
        if not cl:
            continue
        strays = sum(1 for st, _, _ in cl
                     if all(not (e - timedelta(seconds=args.pre) <= st <= e + timedelta(seconds=args.post)) for e in edges))
        s, e = stats[n]["start"], stats[n]["end"]
        emit(f"| {n} | {len(s)}/{n_start} | {statistics.median(s):+.1f}s | {len(e)}/{n_end} | "
             f"{(f'{statistics.median(e):+.1f}s' if e else '-')} | {strays} |" if s else
             f"| {n} | 0/{n_start} | - | {len(e)}/{n_end} | {(f'{statistics.median(e):+.1f}s' if e else '-')} | {strays} |")
    emit("")


def discover(args, lines, marks, emit):
    edges = [(m[0], m[1]) for m in marks if m[1] in ("start", "end")]
    if not edges:
        emit("discover needs start/end marks in marks.txt")
        return
    win = defaultdict(lambda: Counter())   # kind -> template -> count in window
    bg = Counter()
    total_s = (lines[-1][0] - lines[0][0]).total_seconds() if lines else 1
    for ts, t in lines:
        hit = None
        for et, kind in edges:
            d = (ts - et).total_seconds()
            if -args.pre <= d <= args.post:
                hit = kind
                break
        if hit:
            win[hit][t] += 1
        else:
            bg[t] += 1
    for kind in ("start", "end"):
        n_edges = sum(1 for e in edges if e[1] == kind)
        in_s = n_edges * (args.pre + args.post)
        out_s = max(total_s - len(edges) * (args.pre + args.post), 1)
        emit(f"## Templates enriched around break {kind}s ({n_edges} edges)\n")
        emit("| ratio | in-window /edge | background /hour | template |\n|---|---|---|---|")
        rows = []
        for t, c in win[kind].items():
            rate_in = c / in_s
            rate_bg = (bg[t] + 0.5) / out_s
            rows.append((rate_in / rate_bg, c / max(n_edges, 1), bg[t] * 3600 / out_s, t))
        for r, per_edge, per_h, t in sorted(rows, reverse=True)[: args.top]:
            if per_edge < 0.5:
                continue
            emit(f"| {r:.1f} | {per_edge:.1f} | {per_h:.1f} | `{t.replace('|', '/')}` |")
        emit("")


def main():
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    args = parse_args()
    out_lines = []

    def emit(s=""):
        print(s)
        out_lines.append(s)

    offset = read_offset(args.dir)
    marks = read_marks(args.dir, 0.0 if args.marks else offset, args.marks)
    events, lines, first, last = collect(args)
    if args.mode == "discover":
        discover(args, lines, marks, emit)
    else:
        report(args, events, marks, first, last, emit)
    if args.out:
        with open(args.out, "w", encoding="utf-8") as f:
            f.write("\n".join(out_lines) + "\n")


if __name__ == "__main__":
    sys.exit(main())
