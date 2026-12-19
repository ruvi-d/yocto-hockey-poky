# nooelint: oelint.var.mandatoryvar.SRC_URI
# Nothing to fetch: the keys are read from HOCKEY_KEYS_DIR, outside any layer.
SUMMARY = "Keys that verify and decrypt the BBB OTA bundles"
DESCRIPTION = "Installs, from HOCKEY_KEYS_DIR (made by \
               meta-hockey-ota/scripts/hockey-ota-keys.sh), the CA certificate \
               that the bundles' CMS signature must chain to and the AES key \
               and IV that decrypt them, for SWUpdate's -k and -K. Never the \
               signing key. See README-OTA.md."
HOMEPAGE = "https://github.com/ruvi-d/yocto-hockey-poky"
LICENSE = "MIT"
# With no sources there is no file of its own to checksum, so use the
# common MIT text.
# nooelint: oelint.var.licenseremotefile
LIC_FILES_CHKSUM = "file://${COREBASE}/meta/COPYING.MIT;md5=3da9cfbcb788c80a0384361b4de20420"

INHIBIT_DEFAULT_DEPS = "1"
PACKAGE_ARCH = "${MACHINE_ARCH}"

# The AES key must not reach the shared sstate cache. It is still in this
# build's packages and images, as it has to be on the device. (oelint-adv
# does not know this sstate.bbclass variable.)
# nooelint: oelint.vars.mispell.unknown
SSTATE_SKIP_CREATION = "1"

HOCKEY_CA_CERT = "${HOCKEY_KEYS_DIR}/ca.cert.pem"
HOCKEY_AES_DEVICE_KEY = "${HOCKEY_KEYS_DIR}/aes-device.key"

do_configure[noexec] = "1"
do_compile[noexec] = "1"

do_install() {
    for f in ${HOCKEY_CA_CERT} ${HOCKEY_AES_DEVICE_KEY}; do
        if [ ! -f $f ]; then
            bbfatal "$f is missing: run meta-hockey-ota/scripts/hockey-ota-keys.sh (see README-OTA.md)"
        fi
    done
    install -d ${D}${sysconfdir}/swupdate
    install -m 0644 ${HOCKEY_CA_CERT} ${D}${sysconfdir}/swupdate/ca.cert.pem
    install -m 0400 ${HOCKEY_AES_DEVICE_KEY} ${D}${sysconfdir}/swupdate/aes.key
}
# Rebuild when the keys change.
do_install[file-checksums] += "${HOCKEY_CA_CERT}:True ${HOCKEY_AES_DEVICE_KEY}:True"
