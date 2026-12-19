#!/usr/bin/env bash
# Creates the release keystore + keystore.properties, then prints the four values
# that must go into GitHub Actions secrets.
# Run from the repository root. Nothing it writes is tracked by git (see .gitignore).
set -euo pipefail

OUT=${1:-keys/kuchik-release.jks}
ALIAS=${ALIAS:-kuchik}
PASS=${PASS:-$(openssl rand -base64 30 | tr -d '/+=' | head -c 28)}

mkdir -p "$(dirname "$OUT")"
keytool -genkeypair -v -keystore "$OUT" -alias "$ALIAS" \
  -keyalg RSA -keysize 4096 -validity 10950 -storetype PKCS12 \
  -storepass "$PASS" -keypass "$PASS" \
  -dname "CN=Kuchik, OU=Android, O=Kuchik, L=Nuremberg, ST=Bavaria, C=DE"

cat > keystore.properties <<EOF
storeFile=$OUT
storePassword=$PASS
keyAlias=$ALIAS
keyPassword=$PASS
EOF
chmod 600 keystore.properties "$OUT"

echo
echo "Secrets for GitHub (Settings -> Secrets and variables -> Actions):"
echo "  KEYSTORE_BASE64   = $(base64 -w0 "$OUT")"
echo "  KEYSTORE_PASSWORD = $PASS"
echo "  KEY_PASSWORD      = $PASS"
echo "  KEY_ALIAS         = $ALIAS"
