#!/usr/bin/env bash
set -euo pipefail

echo "=== VECTORFALL Android Build & Test Script ==="

if ! command -v java >/dev/null 2>&1; then
  echo "ERROR: JDK 17+ no encontrado en PATH."
  exit 1
fi

if [ -z "${ANDROID_HOME:-}" ] && [ -z "${ANDROID_SDK_ROOT:-}" ]; then
  echo "ERROR: Define ANDROID_HOME o ANDROID_SDK_ROOT apuntando a tu Android SDK (API 35)."
  exit 1
fi

GRADLE_CMD=""
if [ -x "./gradlew" ]; then
  GRADLE_CMD="./gradlew"
elif command -v gradle >/dev/null 2>&1; then
  echo "Generando Gradle Wrapper 8.7..."
  gradle wrapper --gradle-version 8.7
  GRADLE_CMD="./gradlew"
else
  echo "ERROR: Ni ./gradlew ni 'gradle' están disponibles. Instala Gradle 8.7+ o abre el proyecto en Android Studio."
  exit 1
fi

echo "[1/2] Ejecutando tests unitarios (testDebugUnitTest)..."
$GRADLE_CMD :app:testDebugUnitTest --info

echo "[2/2] Compilando APK Debug firmado (assembleDebug)..."
$GRADLE_CMD :app:assembleDebug

APK_PATH="app/build/outputs/apk/debug/app-debug.apk"
if [ -f "$APK_PATH" ]; then
  SIZE_BYTES=$(wc -c < "$APK_PATH")
  echo "=== COMPILACIÓN EXITOSA ==="
  echo "APK: $APK_PATH ($SIZE_BYTES bytes)"
  echo "Para instalar en tu Samsung Galaxy S25 por USB:"
  echo "  adb install -r $APK_PATH"
else
  echo "ERROR: No se encontró el APK esperado en $APK_PATH"
  exit 1
fi
