#!/usr/bin/env bash
# Build the patched AndroidMediaShell receiver APK.
#
# Pipeline: baksmali the original classes3.dex -> overlay the smali in ./smali -> smali assemble
# -> stage a new APK (per-entry compression preserved!) -> zip-align + re-sign.
#
# Requires: java 17, smali/baksmali 2.5.0 + deps on the classpath, uber-apk-signer 1.3.0,
# a personal keystore. Inputs: the unpatched receiver APK (pulled from the device) and YOUR keystore.
#
# GPLv3 — see the repo LICENSE / NOTICE.
set -euo pipefail

ORIGINAL_APK="${ORIGINAL_APK:?set ORIGINAL_APK=/path/to/AndroidMediaShell-original.apk}"
KEYSTORE="${KEYSTORE:?set KEYSTORE=/path/to/keystore.jks}"
KEYSTORE_PASS="${KEYSTORE_PASS:?}"
KEY_ALIAS="${KEY_ALIAS:?}"
OUT=out; WORK=$OUT/work; TREE=$WORK/asm-tree
mkdir -p "$OUT" "$TREE/ajstrick81/morphe/receiver/yttv" "$TREE/org/chromium/chromecast/shell"
# Path your jars (smali/baksmali 2.5.0 + deps):
#   baksmali-2.5.0.jar smali-2.5.0.jar dexlib2-2.5.0.jar guava-27.1-android.jar jcommander-1.78.jar
#   jsr305-3.0.2.jar util-2.5.0.jar antlr-runtime-3.5.3.jar
CP="${SMALI_CP:?set SMALI_CP=baksmali-2.5.0.jar:smali-2.5.0.jar:dexlib2-2.5.0.jar:...:antlr-runtime-3.5.3.jar}"

echo "== 1) extract classes3.dex from the original"
unzip -p "$ORIGINAL_APK" classes3.dex > "$WORK/classes3-orig.dex"

echo "== 2) baksmali the original tree"
java -cp "$CP" org.jf.baksmali.Main disassemble "$WORK/classes3-orig.dex" -o "$TREE"

echo "== 3) overlay our classes + the two registry hooks"
cp smali/ajstrick81/morphe/receiver/yttv/TvShim.smali      "$TREE/ajstrick81/morphe/receiver/yttv/"
cp 'smali/ajstrick81/morphe/receiver/yttv/TvShim$Task.smali' "$TREE/ajstrick81/morphe/receiver/yttv/"
cp 'smali/ajstrick81/morphe/receiver/yttv/TvShim$Cb.smali'   "$TREE/ajstrick81/morphe/receiver/yttv/"

# Replace ONLY the addWebContents method (method-level splice) and APPEND the wcsVivos() helper
# to the receiver's WebContentsRegistry.
python3 - smali/WebContentsRegistry.addWebContents.patched.smali \
          smali/WebContentsRegistry.wcsVivos.smali \
          "$TREE/org/chromium/chromecast/shell/WebContentsRegistry.smali" <<'PY'
import sys
add_new, wcs_new, reg_path = sys.argv[1], sys.argv[2], sys.argv[3]
add_new, wcs_new = open(add_new).read(), open(wcs_new).read()
reg = open(reg_path).read()
i = reg.index('.method static addWebContents')
j = reg.index('.end method', i) + len('.end method')
open(reg_path, 'w').write(reg[:i].rstrip() + '\n' + add_new + reg[j:] + '\n' + wcs_new + '\n')
print('registry spliced:', reg_path)
PY

echo "== 4) assemble classes3"
java -cp "$CP" org.jf.smali.Main assemble "$TREE" -o "$OUT/classes3-new.dex"

echo "== 5) stage (preserve per-entry compression; resources.arsc MUST stay STORED)"
python3 - "$ORIGINAL_APK" "$OUT/classes3-new.dex" "$OUT/stage1.apk" <<'PY'
import sys, zipfile
src_path, dex_path, out_path = sys.argv[1], sys.argv[2], sys.argv[3]
src, dex = zipfile.ZipFile(src_path), open(dex_path, 'rb').read()
with zipfile.ZipFile(out_path, 'w') as out:
    for item in src.infolist():
        data = src.read(item.filename)
        if item.filename == 'classes3.dex':
            out.writestr(zipfile.ZipInfo(item.filename), dex, compress_type=zipfile.ZIP_DEFLATED)
        elif item.filename == 'resources.arsc':
            out.writestr(zipfile.ZipInfo(item.filename, date_time=item.date_time), data, compress_type=zipfile.ZIP_STORED)
        else:  # copy each entry with its ORIGINAL compress_type (STORED stays STORED)
            out.writestr(item, data, compress_type=item.compress_type if item.compress_type in (0, 8) else 8)
print('staged', out_path)
PY

echo "== 6) re-sign (the new dex invalidates the original signature)"
SIGNER="${SIGNER:?set SIGNER=/path/to/uber-apk-signer-1.3.0.jar}"
java -jar "$SIGNER" -a "$OUT/stage1.apk" --allowResign \
    --ks "$KEYSTORE" --ksPass "$KEYSTORE_PASS" --ksKeyPass "$KEYSTORE_PASS" --ksAlias "$KEY_ALIAS" \
    --out "$OUT/signed"
ls -la "$OUT/signed/"
md5sum "$OUT/signed/"*aligned-signed.apk
echo "next: adb push + flash per TESTING.md"
