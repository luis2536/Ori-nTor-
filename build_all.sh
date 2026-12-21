#!/usr/bin/env bash
# Orion Thor — Script automatizado de validación y compilación (Linux / CI / Termux)
# Uso: ./build_all.sh          (compilación rápida con caché)
#      ./build_all.sh --clean  (limpia caché antes de compilar)

set -euo pipefail

DO_CLEAN=false
if [ "${1:-}" = "--clean" ]; then
  DO_CLEAN=true
fi

echo "==> [1/5] Validando Gradle Wrapper..."
chmod +x gradlew
if [ ! -f gradle/wrapper/gradle-wrapper.jar ] || ! unzip -t gradle/wrapper/gradle-wrapper.jar >/dev/null 2>&1; then
  echo "    gradle-wrapper.jar faltante o corrupto. Regenerando con Gradle 8.7..."
  rm -f gradle/wrapper/gradle-wrapper.jar
  if command -v gradle >/dev/null 2>&1; then
    gradle wrapper --gradle-version 8.7
  else
    echo "ERROR: Instala Gradle o restaura gradle/wrapper/gradle-wrapper.jar."
    exit 1
  fi
fi

echo "==> [2/5] Preparando .env..."
if [ ! -f .env ]; then
  if [ -f .env.example ]; then
    cp .env.example .env
  else
    touch .env
  fi
fi
grep -q '^KEYSTORE_PATH=' .env || echo "KEYSTORE_PATH=" >> .env
grep -q '^STORE_PASSWORD=' .env || echo "STORE_PASSWORD=" >> .env
grep -q '^KEY_PASSWORD=' .env || echo "KEY_PASSWORD=" >> .env
grep -q '^KEY_ALIAS=' .env || echo "KEY_ALIAS=" >> .env

echo "==> [3/5] Verificando debug.keystore..."
if [ ! -s debug.keystore ]; then
  if [ -f debug.keystore.base64 ] && tr -d '\r\n ' < debug.keystore.base64 | base64 -d > debug.keystore 2>/dev/null && [ -s debug.keystore ]; then
    echo "    debug.keystore decodificado correctamente."
  else
    rm -f debug.keystore
    keytool -genkeypair -keystore debug.keystore -storepass android -alias androiddebugkey \
      -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
      -dname "CN=Android Debug,O=Android,C=US" -noprompt
  fi
fi

if [ "${DO_CLEAN}" = true ]; then
  echo "==> [4/5] Limpiando build previo..."
  ./gradlew clean --no-daemon
else
  echo "==> [4/5] Omitiendo clean (usa --clean si deseas limpieza total)..."
fi

echo "==> [5/5] Compilando Debug APK, Release APK y Release AAB..."
./gradlew :app:assembleDebug :app:assembleRelease :app:bundleRelease \
  --no-daemon --parallel --build-cache --stacktrace

echo ""
echo "COMPILACIÓN COMPLETADA CON ÉXITO:"
ls -lh app/build/outputs/apk/debug/*.apk 2>/dev/null || true
ls -lh app/build/outputs/apk/release/*.apk 2>/dev/null || true
ls -lh app/build/outputs/bundle/release/*.aab 2>/dev/null || true
