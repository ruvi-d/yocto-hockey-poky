#!/bin/sh
# SPDX-License-Identifier: MIT
#
# Create the signing and encryption keys for the BBB OTA bundles (bbb-ota
# build).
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

die() { echo "hockey-ota-keys.sh: $*" >&2; exit 1; }

# The CA certificate is what devices trust. Keep it whenever it exists, even
# with ca.key.pem moved offline: a new one would not match the signing
# certificate or the boards in the field.
if [ ! -e ca.cert.pem ] && [ ! -e ca.key.pem ]; then
    echo "Creating the CA (ca.key.pem, ca.cert.pem)"
    openssl req -x509 -newkey rsa:4096 -noenc -days "$days" \
        -keyout ca.key.pem -out ca.cert.pem \
        -subj "/O=hockey-poky/CN=hockey-ota development CA" \
        -addext basicConstraints=critical,CA:TRUE \
        -addext keyUsage=critical,keyCertSign,cRLSign
elif [ ! -e ca.cert.pem ]; then
    die "ca.key.pem exists but ca.cert.pem does not: restore ca.cert.pem"
else
    echo "Keeping the existing CA"
fi

if [ ! -e signing.key.pem ] && [ ! -e signing.cert.pem ]; then
    [ -e ca.key.pem ] || die "no ca.key.pem to issue the signing certificate with: bring it back from where it is kept offline"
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
elif [ ! -e signing.key.pem ] || [ ! -e signing.cert.pem ]; then
    die "only one of signing.key.pem and signing.cert.pem exists: restore the other"
else
    echo "Keeping the existing signing certificate"
fi

# Bundles signed with a certificate the devices' CA did not issue are refused.
openssl verify -CAfile ca.cert.pem -purpose smimesign signing.cert.pem >/dev/null ||
    die "signing.cert.pem was not issued by ca.cert.pem"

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
