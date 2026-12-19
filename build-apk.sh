#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if [[ -n "${SDK_TOOLS:-}" ]]; then
 BT="$SDK_TOOLS/android-15"; JAR="$SDK_TOOLS/android-35/android.jar"
else
 SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
 : "${SDK_ROOT:?Set ANDROID_SDK_ROOT (standard Android SDK) or SDK_TOOLS (legacy tool layout)}"
 BT="$SDK_ROOT/build-tools/35.0.0"; JAR="$SDK_ROOT/platforms/android-35/android.jar"
fi
[[ -f "$JAR" && -x "$BT/aapt2" && -x "$BT/d8" && -x "$BT/apksigner" ]] || { echo "Missing Android platform 35 or Android build tools 35.0.0" >&2; exit 1; }
mkdir -p build/{gen,classes,dex,out} deps/ort
if [ ! -f deps/ort/classes.jar ]; then unzip -oq deps/onnxruntime-android-1.20.0.aar -d deps/ort; fi
"$BT/aapt2" compile --dir app/src/main/res -o build/resources.zip
"$BT/aapt2" link -I "$JAR" --manifest app/src/main/AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 34 --version-code 8 --version-name 0.8 --java build/gen -A app/src/main/assets -o build/out/resource.apk build/resources.zip
if [[ -n "${SDK_TOOLS:-}" ]]; then
 java -jar "$SDK_TOOLS/ecj.jar" -8 -proc:none -bootclasspath "$JAR:$BT/core-lambda-stubs.jar" -classpath deps/ort/classes.jar -d build/classes $(find app/src/main/java build/gen -name '*.java')
else
 javac -source 8 -target 8 -proc:none -bootclasspath "$JAR:$BT/core-lambda-stubs.jar" -classpath deps/ort/classes.jar -d build/classes $(find app/src/main/java build/gen -name '*.java')
fi
"$BT/d8" --min-api 26 --lib "$JAR" --output build/dex $(find build/classes -name '*.class') deps/ort/classes.jar
python3 - <<'PY'
import zipfile
from pathlib import Path
with zipfile.ZipFile('build/out/resource.apk','r') as i,zipfile.ZipFile('build/out/unsigned.apk','w') as o:
 for n in i.infolist():o.writestr(n,i.read(n.filename))
 for p in Path('build/dex').glob('*.dex'):o.write(p,p.name,zipfile.ZIP_DEFLATED)
 for p in Path('deps/ort/jni/arm64-v8a').glob('*.so'):o.write(p,'lib/arm64-v8a/'+p.name,zipfile.ZIP_DEFLATED)
PY
if [ ! -f build/debug.keystore ]; then keytool -genkeypair -keystore build/debug.keystore -storepass android -keypass android -alias androiddebugkey -dname "CN=Android Debug,O=Android,C=US" -keyalg RSA -keysize 2048 -validity 10000; fi
"$BT/zipalign" -f 4 build/out/unsigned.apk build/out/aligned.apk
"$BT/apksigner" sign --ks build/debug.keystore --ks-pass pass:android --key-pass pass:android --out build/out/OneImage3D.apk build/out/aligned.apk
"$BT/apksigner" verify --verbose build/out/OneImage3D.apk
"$BT/aapt" dump badging build/out/OneImage3D.apk | head -20
