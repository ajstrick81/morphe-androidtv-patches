#!/usr/bin/env bash
# Log Netflix's playback state and position every 2 s (read-only): SERIAL=<ip:port> playback.sh <out-dir>. Stops on <out-dir>/STOP.
A=${ADB:-adb}; S=${SERIAL:?set SERIAL to the device, e.g. 192.0.2.10:5555}; P=${PKG:-com.netflix.ninja.clone}
END=$(( $(date +%s) + ${MAX_HOURS:-14}*3600 )); last=
while [[ ! -e "$1/STOP" && $(date +%s) -lt $END ]]; do
  l=$(timeout 10 "$A" -s "$S" shell "echo \$(date '+%m-%d %H:%M:%S') pid=\$(pidof $P) \$(dumpsys media_session | grep -A8 'package=$P' | grep -m1 -oE 'state=[A-Z_]+\([0-9]\), position=[0-9-]+') \$(dumpsys activity activities | grep -m1 topResumed | grep -oE '[a-z.]+/[A-Za-z.]+')" 2>/dev/null | tr -d '\r')
  k=${l:15}; [[ -n "$l" && "$k" != "$last" ]] && echo "$l" >> "$1/playback.log"; last=$k; sleep 2
done
