#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"

# Locate Android SDK
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/.local/share/clar-android-sdk}}"
if [ ! -d "$SDK" ]; then
  echo "Android SDK not found. Set ANDROID_HOME or ANDROID_SDK_ROOT." >&2
  exit 1
fi

BUILD_TOOLS="$(find "$SDK/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n 1)"
ANDROID_JAR="$(find "$SDK/platforms" -mindepth 2 -maxdepth 2 -name android.jar | sort -V | tail -n 1)"
if [ -z "$BUILD_TOOLS" ] || [ -z "$ANDROID_JAR" ]; then
  echo "Android build-tools or android.jar missing under $SDK" >&2
  exit 1
fi

# Locate JDK
if [ -z "${JAVA_HOME:-}" ]; then
  if command -v javac >/dev/null 2>&1 && javac -version >/dev/null 2>&1; then
    JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")"
  elif command -v mise >/dev/null 2>&1 && mise where java@temurin-21 >/dev/null 2>&1; then
    JAVA_HOME="$(mise where java@temurin-21)"
  elif command -v mise >/dev/null 2>&1 && mise where java >/dev/null 2>&1; then
    JAVA_HOME="$(mise where java)"
  else
    echo "JDK not found. Install JDK 11+ or set JAVA_HOME." >&2
    exit 1
  fi
fi
export PATH="$JAVA_HOME/bin:$BUILD_TOOLS:$PATH"

# Fetch Shizuku 13.1.5 + AndroidX annotation jars if not cached
JARS="$ROOT/deps/jars"
if [ ! -f "$JARS/shizuku-api.jar" ] || [ ! -f "$JARS/shizuku-provider.jar" ] || [ ! -f "$JARS/annotation-1.3.0.jar" ]; then
  echo "[0/6] Fetching Shizuku 13.1.5 artifacts from Maven Central..."
  mkdir -p "$ROOT/deps" "$JARS"
  MAVEN="https://repo1.maven.org/maven2/dev/rikka/shizuku"
  for mod in aidl api provider shared; do
    curl -fsSL "$MAVEN/$mod/13.1.5/$mod-13.1.5.aar" -o "$ROOT/deps/$mod-13.1.5.aar"
    unzip -p "$ROOT/deps/$mod-13.1.5.aar" classes.jar > "$JARS/shizuku-$mod.jar"
  done
  curl -fsSL "https://dl.google.com/dl/android/maven2/androidx/annotation/annotation/1.3.0/annotation-1.3.0.jar" \
    -o "$JARS/annotation-1.3.0.jar"
fi

# Local signing keystore (stored outside the repo)
KEY_DIR="${KEYSTORE_DIR:-$HOME/.config/fiveg-toggle}"
KEYSTORE="$KEY_DIR/release.jks"
KEY_PASS_FILE="$KEY_DIR/password"

mkdir -p "$KEY_DIR"
chmod 700 "$KEY_DIR"
if [ ! -f "$KEYSTORE" ]; then
  PASS="$(head -c 24 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 24)"
  printf '%s' "$PASS" > "$KEY_PASS_FILE"
  chmod 600 "$KEY_PASS_FILE"
  keytool -genkeypair -v \
    -keystore "$KEYSTORE" \
    -storepass "$PASS" \
    -keypass "$PASS" \
    -alias fivegtoggle \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=5G Modu, OU=OpenSource, O=Community, C=TR" >/dev/null 2>&1
  chmod 600 "$KEYSTORE"
fi
PASS="$(cat "$KEY_PASS_FILE")"

BUILD="$ROOT/build"
rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex" "$BUILD/res-flat"

echo "[1/6] Compiling AIDL..."
aidl -I"$ROOT/src/aidl" -o"$BUILD/gen" "$ROOT/src/aidl/com/clar/fivegtoggle/INetworkModeService.aidl"

echo "[2/6] Compiling & linking resources..."
aapt2 compile --dir "$ROOT/res" -o "$BUILD/res-flat/resources.zip"
aapt2 link \
  -I "$ANDROID_JAR" \
  --manifest "$ROOT/AndroidManifest.xml" \
  --java "$BUILD/gen" \
  -o "$BUILD/resources.apk" \
  "$BUILD/res-flat/resources.zip"

echo "[3/6] Compiling Java sources..."
SHIZUKU_CP="$JARS/shizuku-api.jar:$JARS/shizuku-provider.jar:$JARS/shizuku-aidl.jar:$JARS/shizuku-shared.jar:$JARS/annotation-1.3.0.jar"
mapfile -t JAVA_FILES < <(find "$ROOT/src/java" "$BUILD/gen" -name '*.java')
javac --release 11 \
  -classpath "$ANDROID_JAR:$SHIZUKU_CP" \
  -d "$BUILD/classes" \
  "${JAVA_FILES[@]}"

echo "[4/6] Dexing with d8..."
jar cf "$BUILD/app-classes.jar" -C "$BUILD/classes" .
d8 --min-api 29 --lib "$ANDROID_JAR" --output "$BUILD/dex" \
  "$BUILD/app-classes.jar" \
  "$JARS/shizuku-api.jar" \
  "$JARS/shizuku-provider.jar" \
  "$JARS/shizuku-aidl.jar" \
  "$JARS/shizuku-shared.jar"

echo "[5/6] Packaging & zipaligning..."
cp "$BUILD/resources.apk" "$BUILD/unsigned.apk"
(cd "$BUILD/dex" && zip -q "$BUILD/unsigned.apk" classes*.dex)
zipalign -f -p 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"

echo "[6/6] Signing & verifying APK..."
apksigner sign \
  --ks "$KEYSTORE" \
  --ks-key-alias fivegtoggle \
  --ks-pass "pass:$PASS" \
  --key-pass "pass:$PASS" \
  --out "$BUILD/5G-Modu.apk" \
  "$BUILD/aligned.apk"
apksigner verify --verbose "$BUILD/5G-Modu.apk" | head -n 5

ls -lh "$BUILD/5G-Modu.apk"
