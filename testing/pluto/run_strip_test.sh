#!/usr/bin/env bash
# Host test for the Pluto 5.66 VOD strip (PlutoDashManifestProbe). Compiles the real
# extension source against the stand-ins in testing/pluto/stubs and runs the checks.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
root="$(cd "$here/../.." && pwd)"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
javac -encoding UTF-8 -d "$out" \
  $(find "$here/stubs" -name '*.java') \
  "$root/extensions/extension/src/main/java/ajstrick81/morphe/extension/pluto/ads/PlutoDashManifestProbe.java" \
  "$here/TestPlutoStrip.java"
java -Dfile.encoding=UTF-8 -Dpluto.fixtures="$here/fixtures" -cp "$out" ajstrick81.morphe.extension.pluto.ads.TestPlutoStrip
