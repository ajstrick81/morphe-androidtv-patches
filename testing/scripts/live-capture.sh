#!/usr/bin/env bash
# Whole-event logcat + device-health capture for live-sports ad-break research.
#
# Read-only on the device: it never clears logcat, installs, force-stops or
# changes settings. It only reads logcat, /proc/meminfo and dumpsys.
#
# Two long-running modes, each meant for its own background job:
#
#   live-capture.sh logcat <out-dir>   # logcat -v time, rotated every ROTATE_MIN minutes,
#                                      # reconnects (resuming from the last timestamp) if adb drops
#   live-capture.sh health <out-dir>   # one health/CMA/playback snapshot every HEALTH_SEC seconds
#   live-capture.sh mark <out-dir> <text>   # append "<PC wall time> | <device time> | text" to marks.txt
#   live-capture.sh stop <out-dir>     # touch STOP; both loops exit within a few seconds
#
# Env: ADB (default E: SDK adb), SERIAL (default 192.168.12.209:5555),
#      PKG (default Prime Video ATV), ROTATE_MIN (30), HEALTH_SEC (60), MAX_HOURS (6).
#
# Example (tonight's NBA game on Prime Video):
#   OUT="/e/Morphe/logs/Prime Video/nba-2026-12-11"
#   testing/scripts/live-capture.sh logcat "$OUT"     # background job 1
#   testing/scripts/live-capture.sh health "$OUT"     # background job 2
#   testing/scripts/live-capture.sh stop   "$OUT"     # after the game

set -u
ADB="${ADB:-/e/Android/Sdk/platform-tools/adb.exe}"
SERIAL="${SERIAL:-192.168.12.209:5555}"
PKG="${PKG:-com.amazon.amazonvideo.livingroom}"
ROTATE_MIN="${ROTATE_MIN:-30}"
HEALTH_SEC="${HEALTH_SEC:-60}"
MAX_HOURS="${MAX_HOURS:-6}"

MODE="${1:-}"; OUT="${2:-}"
[[ -n "$MODE" && -n "$OUT" ]] || { sed -n 2,22p "$0"; exit 2; }
mkdir -p "$OUT/logcat" "$OUT/health"

adbs() { "$ADB" -s "$SERIAL" "$@"; }
now()  { date '+%Y-%m-%d %H:%M:%S'; }
DEADLINE=$(( $(date +%s) + MAX_HOURS * 3600 ))
stopped() { [[ -e "$OUT/STOP" ]] || (( $(date +%s) > DEADLINE )); }

ensure_connected() {
    until adbs get-state >/dev/null 2>&1; do
        stopped && return 1
        echo "$(now) adb not connected, reconnecting $SERIAL" >> "$OUT/capture-events.log"
        "$ADB" connect "$SERIAL" >> "$OUT/capture-events.log" 2>&1
        sleep 5
    done
}

clock_offset() {
    # PC epoch vs device epoch, so the user's wall-clock marks line up with log stamps.
    local pc dev
    pc=$(date +%s.%N); dev=$(adbs shell 'date +%s.%N' | tr -d '\r')
    echo "$(now) clock pc=$pc device=$dev offset_s=$(awk -v a="$pc" -v b="$dev" 'BEGIN{printf "%.3f", a-b}')" \
        >> "$OUT/capture-events.log"
}

case "$MODE" in
logcat)
    rm -f "$OUT/STOP"
    echo "$(now) logcat capture start serial=$SERIAL rotate=${ROTATE_MIN}m" >> "$OUT/capture-events.log"
    since=""
    while ! stopped; do
        ensure_connected || break
        clock_offset
        args=(logcat -v time)
        # Resume from the last stamp we wrote so a reconnect neither drops nor
        # (much) duplicates lines. First run takes the whole ring buffer.
        [[ -n "$since" ]] && args+=(-T "$since")
        echo "$(now) logcat stream open since='${since:-<buffer start>}'" >> "$OUT/capture-events.log"
        # gawk rotates by PC wall clock. adb runs as a tracked background job so
        # STOP / the deadline can kill it (closing the pipe alone does not stop
        # adb.exe on Windows; it would hang the loop).
        # Call the exe directly (not the adbs function) so $! is adb.exe itself,
        # not a bash subshell.
        "$ADB" -s "$SERIAL" "${args[@]}" 2>>"$OUT/capture-events.log" > >(gawk -v dir="$OUT/logcat" -v rot="$ROTATE_MIN" '
            function fname(t) { return sprintf("%s/logcat-%s.log", dir, strftime("%Y%m%d-%H%M", t - t % (rot*60))) }
            {
                t = systime()
                f = fname(t)
                if (f != cur) { if (cur != "") close(cur); cur = f }
                print >> cur
                if (++n % 50 == 0) fflush(cur)
            }') &
        lpid=$!
        while kill -0 "$lpid" 2>/dev/null; do
            if stopped; then
                # Kill the native adb.exe by its Windows pid; a plain msys kill can
                # leave it orphaned and still streaming.
                wp=$(cat "/proc/$lpid/winpid" 2>/dev/null)
                [[ -n "$wp" ]] && taskkill //F //PID "$wp" >/dev/null 2>&1
                kill "$lpid" 2>/dev/null; break
            fi
            sleep 2
        done
        wait "$lpid" 2>/dev/null
        sleep 2   # let gawk drain and close its file
        last=$(ls -1 "$OUT/logcat"/logcat-*.log 2>/dev/null | tail -1)
        [[ -n "$last" ]] && since=$(tail -n 1 "$last" | cut -c1-18)
        echo "$(now) logcat stream closed (last stamp '$since')" >> "$OUT/capture-events.log"
        stopped || sleep 3
    done
    echo "$(now) logcat capture stop" >> "$OUT/capture-events.log"
    ;;
health)
    echo "$(now) health capture start every ${HEALTH_SEC}s" >> "$OUT/capture-events.log"
    while ! stopped; do
        ensure_connected || break
        stamp=$(date '+%Y%m%d-%H%M%S')
        {
            echo "=== $(now) pc | $(adbs shell date '+%m-%d_%H:%M:%S' | tr -d '\r') device"
            adbs shell "uptime; grep -E 'MemFree|MemAvailable|CmaTotal|CmaFree' /proc/meminfo; \
                echo pid=\$(pidof $PKG); \
                dumpsys media_session | grep -A3 'package=$PKG' | grep -E 'package=|state=PlaybackState' | head -2; \
                dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | head -2; \
                dumpsys meminfo $PKG | grep -E 'TOTAL PSS|TOTAL RSS|Graphics:' | head -3" 2>&1 | tr -d '\r'
        } > "$OUT/health/health-$stamp.txt"
        # One-line summary for quick scanning.
        awk -v s="$stamp" '/CmaFree/{c=$2} /MemAvailable/{m=$2} /state=PlaybackState/{p=$0; sub(/.*state=PlaybackState \{state=/,"",p); sub(/,.*/,"",p); pos=$0; sub(/.*position=/,"",pos); sub(/,.*/,"",pos)} /^pid=/{pid=$0}
            END{ if (pos > 1e12) pos = pos " (" strftime("%H:%M:%S", int(pos/1000)) " live-UTC-pos)";
                 printf "%s CmaFree=%sKB MemAvail=%sKB play=%s pos=%s %s\n", s, c, m, p, pos, pid}' \
            "$OUT/health/health-$stamp.txt" >> "$OUT/health-summary.log"
        for _ in $(seq 1 "$HEALTH_SEC"); do stopped && break; sleep 1; done
    done
    echo "$(now) health capture stop" >> "$OUT/capture-events.log"
    ;;
mark)
    shift 2
    dev=$(adbs shell "date '+%m-%d %H:%M:%S'" 2>/dev/null | tr -d '\r')
    echo "$(now) | device ${dev:-?} | $*" | tee -a "$OUT/marks.txt"
    ;;
stop)
    touch "$OUT/STOP"; echo "$(now) STOP requested" >> "$OUT/capture-events.log"
    ;;
*) sed -n 2,22p "$0"; exit 2 ;;
esac
