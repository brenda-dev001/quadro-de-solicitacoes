#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ -e certificados/localhost.p12 ]]; then
    echo 'O certificado local já existe.'
    exit 0
fi
mkdir -p certificados
umask 077
QUADRO_CERT_PASSWORD=$(openssl rand -hex 32)
export QUADRO_CERT_PASSWORD
keytool -genkeypair -alias localhost -keyalg RSA -keysize 2048 -validity 365 \
    -storetype PKCS12 -keystore certificados/localhost.p12 \
    -storepass:env QUADRO_CERT_PASSWORD -keypass:env QUADRO_CERT_PASSWORD \
    -dname 'CN=localhost' -ext 'SAN=dns:localhost,ip:127.0.0.1'
printf '\nSSL_KEY_STORE_PASSWORD=%s\n' "$QUADRO_CERT_PASSWORD" >> application-local.properties
unset QUADRO_CERT_PASSWORD
echo 'HTTPS preparado. Certificado e configuração local são ignorados pelo Git.'
