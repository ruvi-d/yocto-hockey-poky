#!/bin/sh
# SPDX-License-Identifier: MIT
#
# Create the signing and encryption keys for the BBB OTA bundles (bbb-ota
# build). See README-OTA.md.
#
# Usage: meta-hockey-ota/scripts/hockey-ota-keys.sh [<dir>]
#   <dir> defaults to keys/hockey-ota at the root of the yocto-hockey-poky
#   repo, which git ignores and which is HOCKEY_KEYS_DIR's default.
#
# Creates, and never overwrites:
#   ca.key.pem, ca.cert.pem     A CA for the bundle signatures. Only
#                               ca.cert.pem goes on the device (SWUpdate -k).
#                               Keep ca.key.pem offline once you have
#                               issued the signing certificate.
#   signing.key.pem,            The certificate and key the build signs
#   signing.cert.pem            sw-description with (CMS). Issued by the CA,
#                               so it can be replaced without touching devices.
#   aes-build.key               AES-256 key and IV for the build
#                               (SWUPDATE_AES_FILE: "key=" and "iv=" lines).
#   aes-device.key              The same key and IV for the device
#                               (SWUpdate -K: "<key> <iv>" on one line).
#
# These are development keys: unencrypted private keys in a folder on the
# build machine. Production keys belong in an HSM or at least a protected
# signing host.
set -eu

repo=$(cd "$(dirname "$0")/../.." && pwd)
dir=${1:-$repo/keys/hockey-ota}
days=3650

mkdir -p "$dir"
chmod 700 "$dir"
cd "$dir"
umask 077

if [ ! -e ca.key.pem ]; then
    echo "Creating the CA (ca.key.pem, ca.cert.pem)"
    openssl req -x509 -newkey rsa:4096 -noenc -days "$days" \
        -keyout ca.key.pem -out ca.cert.pem \
        -subj "/O=hockey-poky/CN=hockey-ota development CA" \
        -addext basicConstraints=critical,CA:TRUE \
        -addext keyUsage=critical,keyCertSign,cRLSign
else
    echo "Keeping the existing CA"
fi

if [ ! -e signing.key.pem ]; then
    echo "Creating the signing certificate (signing.key.pem, signing.cert.pem)"
    # SWUpdate checks the signer for keyUsage digitalSignature and, by
    # default, extendedKeyUsage emailProtection (S/MIME signing).
    openssl req -new -newkey rsa:4096 -noenc \
        -keyout signing.key.pem -out signing.csr.pem \
        -subj "/O=hockey-poky/CN=hockey-ota development signing"
    printf '%s\n' \
        'basicConstraints=critical,CA:FALSE' \
        'keyUsage=critical,digitalSignature' \
        'extendedKeyUsage=emailProtection' \
        'subjectKeyIdentifier=hash' \
        'authorityKeyIdentifier=keyid' > signing.ext
    openssl x509 -req -in signing.csr.pem -days "$days" \
        -CA ca.cert.pem -CAkey ca.key.pem -CAcreateserial \
        -extfile signing.ext -out signing.cert.pem
    rm -f signing.csr.pem signing.ext
    openssl verify -CAfile ca.cert.pem -purpose smimesign signing.cert.pem
else
    echo "Keeping the existing signing certificate"
fi

if [ ! -e aes-build.key ]; then
    echo "Creating the AES-256 key and IV (aes-build.key, aes-device.key)"
    key=$(openssl rand -hex 32)
    iv=$(openssl rand -hex 16)
    printf 'key=%s\niv=%s\n' "$key" "$iv" > aes-build.key
    printf '%s %s\n' "$key" "$iv" > aes-device.key
else
    echo "Keeping the existing AES key"
fi

chmod 644 ca.cert.pem signing.cert.pem
echo "Keys are in $dir"
