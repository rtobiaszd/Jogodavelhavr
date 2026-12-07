#!/bin/bash
# Build manual do APK (usado nesta VM, onde o daemon do Gradle 8.7 falha
# no handshake de socket). Monta o APK com aapt2 + javac + d8 + zipalign
# + apksigner. No PC do Roberto, o build normal e ./gradlew assembleDebug.
set -e
cd "$(dirname "$0")"

export JAVA_HOME="$HOME/workspace/jdk17"
export PATH="$JAVA_HOME/bin:$PATH"
export ANDROID_HOME="$HOME/workspace/android-sdk"
BT="$ANDROID_HOME/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_HOME/platforms/android-34/android.jar"
SRC="app/src/main/java/com/rtzd/jogodavelha/java"
OUT="build/manual"
KEYSTORE="$HOME/workspace/debug.keystore"

mkdir -p "$OUT/classes" "$OUT/dex"
rm -f "$OUT/app.unsigned.apk" "$OUT/app.aligned.apk" app-java.apk

"$BT/aapt2" link -o "$OUT/app.unsigned.apk" \
  --manifest app/src/main/AndroidManifest.xml \
  -I "$ANDROID_JAR" --auto-add-overlay \
  --min-sdk-version 29 --target-sdk-version 34

"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 8 -target 8 -bootclasspath "$ANDROID_JAR" \
  -d "$OUT/classes" \
  "$SRC/MainActivity.java" "$SRC/TicTacToeLogic.java" \
  "$SRC/BoardRenderer.java" "$SRC/LanManager.java"

"$BT/d8" --lib "$ANDROID_JAR" --output "$OUT/dex" \
  $(find "$OUT/classes" -name "*.class")

# Junta o classes.dex no APK (o aapt2 nao inclui dex).
python3 - "$OUT" <<'PYEOF'
import sys, zipfile, shutil, os
out = sys.argv[1]
src_apk = os.path.join(out, "app.unsigned.apk")
tmp = os.path.join(out, "app.tmp.apk")
dex = os.path.join(out, "dex", "classes.dex")
with zipfile.ZipFile(src_apk) as zin, zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED) as zout:
    for item in zin.infolist():
        zout.writestr(item, zin.read(item.filename))
    zout.write(dex, "classes.dex")
shutil.move(tmp, os.path.join(out, "app.unaligned.apk"))
PYEOF

"$BT/zipalign" -f 4 "$OUT/app.unaligned.apk" "$OUT/app.aligned.apk"
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android \
  --ks-key-alias androiddebugkey --key-pass pass:android \
  --out app-java.apk "$OUT/app.aligned.apk"
"$BT/apksigner" verify --verbose app-java.apk
ls -lh app-java.apk
