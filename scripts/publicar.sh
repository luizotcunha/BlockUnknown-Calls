#!/usr/bin/env bash
# Publica a versão atual no GitHub: envia main e a tag, e cria o Release com o
# APK. O app instalado encontra e baixa a versão nova sozinho.
# Antes, suba versionCode e versionName em app/build.gradle.kts e faça o commit.
# Uso: scripts/publicar.sh ["novidades desta versão"]
set -euo pipefail
cd "$(dirname "$0")/.."
VERSAO=$(sed -nE 's/.*versionName = "([0-9]+(\.[0-9]+){0,2})".*/\1/p' app/build.gradle.kts)
[ -n "$VERSAO" ] || { echo "versionName inválido em app/build.gradle.kts"; exit 1; }
TAG="v$VERSAO"
NOTAS="${1:-Versão $VERSAO}"
# Chave que assinou as versões já publicadas. Com outra, o Android recusa a atualização.
CHAVE=f3df5d3f329dc0f0d18a3b39c5b70e171c585d96538d57623d66b63f2688208d

[ "$(git branch --show-current)" = main ] || { echo "Publique a partir do main"; exit 1; }
[ -z "$(git status --porcelain)" ] || { echo "Há mudanças sem commit"; exit 1; }

sh ./gradlew testDebugUnitTest assembleDebug
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
APKSIGNER=$(ls -d "$SDK"/build-tools/*/apksigner | sort -V | tail -1)
CERTS=$("$APKSIGNER" verify --print-certs app/build/outputs/apk/debug/app-debug.apk)
grep -q "$CHAVE" <<<"$CERTS" || { echo "APK assinado com outra chave; publique na máquina que tem a chave original"; exit 1; }

# O nome do arquivo é o que o app procura (Release.kt).
APK="app/build/outputs/apk/$TAG.apk"
cp -f app/build/outputs/apk/debug/app-debug.apk "$APK"

git rev-parse -q --verify "refs/tags/$TAG" >/dev/null || git tag -a "$TAG" -m "Versão $VERSAO"
[ "$(git rev-parse "$TAG^{commit}")" = "$(git rev-parse HEAD)" ] || { echo "A tag $TAG não aponta para o commit atual; suba a versão"; exit 1; }
git push origin main "$TAG"
gh release create "$TAG" "$APK" --verify-tag --latest --title "$TAG" --notes "$NOTAS"
