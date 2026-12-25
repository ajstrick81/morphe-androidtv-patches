#!/usr/bin/env bash
# Append adtrace.js to the ad-kill script of an already patched Netflix APK and re-sign it.
#   build-trace-apk.sh <patched.apk> <out.apk>
# Env: BUILD_TOOLS, JAVA (17), BC_JAR (a Morphe CLI jar, for BouncyCastle), KEYSTORE
set -euo pipefail
IN=$1; OUT=$2; HERE=$(cd "$(dirname "$0")" && pwd -W 2>/dev/null || pwd)
BUILD_TOOLS=${BUILD_TOOLS:-E:/Android/Sdk/build-tools/36.0.0}
JAVA=${JAVA:-"/c/Program Files/Eclipse Adoptium/jdk-17.0.18.8-hotspot/bin/java"}
BC_JAR=${BC_JAR:-E:/Tools/morphe-cli-1.9.1-all.jar}
KEYSTORE=${KEYSTORE:-E:/Tools/morphe-data/morphe.keystore}
python -I - "$IN" "$OUT.tmp" "$HERE/adtrace.js" <<'PY'
import sys,zipfile
src,dst,js=sys.argv[1:]; S='lib/armeabi-v7a/libgadget.script.so'
with zipfile.ZipFile(src) as zi, zipfile.ZipFile(dst,'w') as zo:
    for i in zi.infolist():
        if i.filename.startswith('META-INF/') and i.filename.endswith(('.SF','.RSA','.MF','.EC','.DSA')): continue
        d=zi.read(i)
        if i.filename==S:
            assert b'ADTRACE' not in d,'already a trace build'
            d+=b'\n'+open(js,'rb').read().replace(b'\r\n',b'\n'); print('household', 'ON' if b'HH_ENABLED=true' in d else 'off')
        n=zipfile.ZipInfo(i.filename,(1981,1,1,1,1,2)); n.compress_type=i.compress_type; n.external_attr=i.external_attr; zo.writestr(n,d)
PY
"$BUILD_TOOLS/zipalign.exe" -f -p 4 "$OUT.tmp" "$OUT.al"
"$JAVA" -cp "$BUILD_TOOLS/lib/apksigner.jar;$BC_JAR" com.android.apksigner.ApkSignerTool sign --ks "$KEYSTORE" --ks-type BKS \
  --provider-class org.bouncycastle.jce.provider.BouncyCastleProvider --ks-key-alias Morphe --ks-pass pass: --key-pass pass:Morphe --out "$OUT" "$OUT.al"
rm -f "$OUT.tmp" "$OUT.al" "$OUT.idsig"
"$JAVA" -cp "$BUILD_TOOLS/lib/apksigner.jar" com.android.apksigner.ApkSignerTool verify --print-certs "$OUT" | grep SHA-256
