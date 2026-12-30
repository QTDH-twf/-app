#!/usr/bin/env bash
# 在 GitHub Codespaces（或任意 Ubuntu 环境）里直接编译 APK
set -euo pipefail
cd "$(dirname "$0")"

echo "== 0/4 检查基础工具 =="
if ! command -v unzip >/dev/null 2>&1; then
  sudo apt-get update -qq
  sudo apt-get install -y -qq unzip
fi

echo "== 1/4 检查 Java =="
if ! java -version >/dev/null 2>&1; then
  sudo apt-get update -qq
  sudo apt-get install -y -qq openjdk-17-jdk-headless
fi
if [ -z "${JAVA_HOME:-}" ]; then
  JAVA_BIN="$(readlink -f "$(command -v java)")"
  export JAVA_HOME="$(dirname "$(dirname "$JAVA_BIN")")"
fi
java -version

echo "== 2/4 检查 Android SDK =="
export ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
if [ ! -d "$ANDROID_HOME/platforms/android-34" ]; then
  mkdir -p "$ANDROID_HOME"
  TMP="$(mktemp -d)"
  curl -sSL -o "$TMP/cmdtools.zip" https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
  unzip -q -o "$TMP/cmdtools.zip" -d "$TMP"
  rm -rf "$ANDROID_HOME/cmdline-tools"
  mkdir -p "$ANDROID_HOME/cmdline-tools"
  mv "$TMP/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
  yes | sdkmanager --licenses >/dev/null 2>&1 || true
  sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0" >/dev/null
fi

echo "== 3/4 检查 Gradle =="
if ! command -v gradle >/dev/null 2>&1; then
  TMP2="$(mktemp -d)"
  curl -sSL -o "$TMP2/gradle.zip" https://services.gradle.org/distributions/gradle-8.9-bin.zip
  unzip -q -o "$TMP2/gradle.zip" -d "$TMP2"
  export PATH="$TMP2/gradle-8.9/bin:$PATH"
fi
gradle --version

echo "== 4/4 编译 APK =="
echo "sdk.dir=$ANDROID_HOME" > local.properties
gradle :app:assembleDebug --no-daemon

APK="$(pwd)/app/build/outputs/apk/debug/app-debug.apk"
ls -lh "$APK"
echo ""
echo "编译完成：$APK"
echo "在左侧文件树里找到 app/build/outputs/apk/debug/app-debug.apk，右键 → 下载。"
