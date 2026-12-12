#!/usr/bin/env python3
"""Dependency-free PCAPdroid pcap reader: host inventory + per-flow timeline.

For live-break work: which hosts/flows does the app use, and does anything
start, stop or change volume at a break edge? Reads classic pcap (PCAPdroid
pcap_file mode, LINKTYPE_RAW / IPv4) without scapy or tshark.

Usage:
  python -I testing/scripts/pcap-timeline.py CAPTURE.pcap [--edges "HH:MM:SS[.mmm],..."]
         [--bucket 5] [--top 25] [--tz-offset-h -6]

Output:
  1. DNS answers (name -> IPs, first-seen time) and TLS SNI per flow.
  2. Flow table: proto, remote ip:port, host name, first/last seen, bytes down/up.
  3. Byte-rate timeline per top flow in --bucket second bins, with the --edges
     (e.g. decoder fps switches from logcat) marked, so a flow that only carries
     data during breaks, or a new connection at an edge, stands out.
Times are printed in local wall clock (--tz-offset-h, default -6 = CST).
"""
import argparse
import struct
import sys
from collections import defaultdict
from datetime import datetime, timedelta, timezone


def read_packets(path):
    with open(path, "rb") as f:
        hdr = f.read(24)
        magic = hdr[:4]
        if magic in (b"\xd4\xc3\xb2\xa1", b"\x4d\x3c\xb2\xa1"):
            e = "<"
        elif magic in (b"\xa1\xb2\xc3\xd4", b"\xa1\xb2\x3c\x4d"):
            e = ">"
        else:
            sys.exit("not a classic pcap (pcapng unsupported): magic=" + magic.hex())
        nano = magic in (b"\x4d\x3c\xb2\xa1", b"\xa1\xb2\x3c\x4d")
        linktype = struct.unpack(e + "I", hdr[20:24])[0]
        while True:
            ph = f.read(16)
            if len(ph) < 16:
                return
            sec, frac, incl, _orig = struct.unpack(e + "IIII", ph)
            data = f.read(incl)
            if len(data) < incl:
                return  # truncated tail of a file still being written
            t = sec + frac / (1e9 if nano else 1e6)
            if linktype == 1:      # Ethernet
                if len(data) < 14:
                    continue
                data = data[14:]
            elif linktype == 113:  # Linux cooked
                data = data[16:]
            yield t, data


def parse_dns_answers(payload):
    """Return [(name, ip)] for A records in a DNS response."""
    out = []
    try:
        if len(payload) < 12:
            return out
        flags, qd, an = struct.unpack(">HHH", payload[2:8])
        if not flags & 0x8000:
            return out

        def name_at(off, depth=0):
            labels = []
            while depth < 20:
                ln = payload[off]
                if ln == 0:
                    return ".".join(labels), off + 1
                if ln & 0xC0 == 0xC0:
                    ptr = struct.unpack(">H", payload[off:off + 2])[0] & 0x3FFF
                    n, _ = name_at(ptr, depth + 1)
                    labels.append(n)
                    return ".".join(labels), off + 2
                labels.append(payload[off + 1:off + 1 + ln].decode("ascii", "replace"))
                off += 1 + ln
            return ".".join(labels), off

        off = 12
        qname = ""
        for _ in range(qd):
            qname, off = name_at(off)
            off += 4
        for _ in range(an):
            _n, off = name_at(off)
            typ, _cls, _ttl, rdlen = struct.unpack(">HHIH", payload[off:off + 10])
            off += 10
            if typ == 1 and rdlen == 4:
                out.append((qname, ".".join(str(b) for b in payload[off:off + 4])))
            off += rdlen
    except (IndexError, struct.error):
        pass
    return out


def parse_sni(payload):
    """TLS ClientHello -> SNI host, else None."""
    try:
        if len(payload) < 43 or payload[0] != 0x16 or payload[5] != 0x01:
            return None
        p = 43
        p += 1 + payload[p]                                    # session id
        p += 2 + struct.unpack(">H", payload[p:p + 2])[0]      # cipher suites
        p += 1 + payload[p]                                    # compression
        end = p + 2 + struct.unpack(">H", payload[p:p + 2])[0]
        p += 2
        while p + 4 <= end:
            et, el = struct.unpack(">HH", payload[p:p + 4])
            if et == 0:
                ln = struct.unpack(">H", payload[p + 7:p + 9])[0]
                return payload[p + 9:p + 9 + ln].decode("ascii", "replace")
            p += 4 + el
    except (IndexError, struct.error):
        pass
    return None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("pcap")
    ap.add_argument("--edges", default="", help="comma list of HH:MM:SS[.mmm] local times to mark")
    ap.add_argument("--bucket", type=float, default=5.0)
    ap.add_argument("--top", type=int, default=25)
    ap.add_argument("--tz-offset-h", type=float, default=-6.0)
    a = ap.parse_args()
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    tz = timezone(timedelta(hours=a.tz_offset_h))

    def lt(t):
        return datetime.fromtimestamp(t, tz).strftime("%H:%M:%S.%f")[:-3]

    ip_names = defaultdict(set)
    dns_first = {}
    flows = {}   # key (proto, local_port, rip, rport) -> dict
    for t, d in read_packets(a.pcap):
        if len(d) < 20 or d[0] >> 4 != 4:
            continue
        ihl = (d[0] & 0x0F) * 4
        proto = d[9]
        src = ".".join(str(b) for b in d[12:16])
        dst = ".".join(str(b) for b in d[16:20])
        tot = struct.unpack(">H", d[2:4])[0]
        seg = d[ihl:]
        if proto not in (6, 17) or len(seg) < 8:
            continue
        sport, dport = struct.unpack(">HH", seg[:4])
        if proto == 6:
            off = (seg[12] >> 4) * 4
            payload = seg[off:]
        else:
            payload = seg[8:]
        local = src.startswith("10.215.173.")  # PCAPdroid's VPN address space
        if local:
            key, up = (proto, sport, dst, dport), True
        else:
            key, up = (proto, dport, src, sport), False
        fl = flows.setdefault(key, {"first": t, "last": t, "down": 0, "up": 0,
                                    "sni": None, "bins": defaultdict(int)})
        fl["last"] = t
        n = max(tot - ihl, 0)
        fl["up" if up else "down"] += n
        if not up:
            fl["bins"][int(t // a.bucket)] += n
        if proto == 17 and not up and sport == 53:
            for name, ip in parse_dns_answers(payload):
                ip_names[ip].add(name)
                dns_first.setdefault(name, t)
        if proto == 6 and up and fl["sni"] is None and payload:
            fl["sni"] = parse_sni(payload)

    print("## DNS names (first seen)\n")
    for name, t in sorted(dns_first.items(), key=lambda x: x[1]):
        print(f"- {lt(t)} {name}")
    print("\n## Flows (by bytes down)\n")
    print("| proto | remote | name (SNI / DNS) | first | last | MB down | KB up |\n|---|---|---|---|---|---|---|")
    rows = sorted(flows.items(), key=lambda kv: -kv[1]["down"])
    for (proto, lport, rip, rport), fl in rows:
        if rport == 53:
            continue
        name = fl["sni"] or ",".join(sorted(ip_names.get(rip, []))) or "?"
        print(f"| {'TCP' if proto == 6 else 'UDP'} | {rip}:{rport} | {name} | {lt(fl['first'])} | "
              f"{lt(fl['last'])} | {fl['down']/1e6:.2f} | {fl['up']/1e3:.1f} |")

    edges = []
    if a.edges and rows:
        day = datetime.fromtimestamp(rows[0][1]["first"], tz).date()
        for e in a.edges.split(","):
            e = e.strip()
            fmt = "%H:%M:%S.%f" if "." in e else "%H:%M:%S"
            edges.append(datetime.combine(day, datetime.strptime(e, fmt).time(), tz).timestamp())
    print(f"\n## Byte-rate timeline, top {a.top} flows, {a.bucket:g}s bins (KB/bin; '|' marks an edge)\n")
    top = [kv for kv in rows if kv[0][3] != 53][: a.top]
    if not top:
        return
    t0 = min(fl["first"] for _, fl in top)
    t1 = max(fl["last"] for _, fl in top)
    b0, b1 = int(t0 // a.bucket), int(t1 // a.bucket)
    edge_bins = {int(e // a.bucket) for e in edges}
    for (proto, lport, rip, rport), fl in top:
        name = (fl["sni"] or ",".join(sorted(ip_names.get(rip, []))) or rip)[:38]
        cells = []
        for b in range(b0, b1 + 1):
            v = fl["bins"].get(b, 0) / 1e3
            c = " " if v == 0 else ("." if v < 10 else ("o" if v < 200 else "O"))
            cells.append(("|" + c) if b in edge_bins else c)
        print(f"{name:38} {rport:>5} {''.join(cells)}")
    print(f"\n(bins from {lt(b0 * a.bucket)} to {lt((b1 + 1) * a.bucket)}; ' '=0 '.'<10KB 'o'<200KB 'O'>=200KB)")


if __name__ == "__main__":
    main()
