# Common part of the hockey-update and hockey-update-rootfs bundles: signed,
# encrypted .swu files for SWUpdate on the BBB OTA build. Each recipe has its
# own sw-description, in a folder named after it. See README-OTA.md.
HOMEPAGE = "https://github.com/ruvi-d/yocto-hockey-poky"
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://update-counter.lua;beginline=1;endline=1;md5=8d2fcd2e0081d573d8a604e9c85f3847"

inherit swupdate

# Every file in SRC_URI but sw-description goes into the .swu.
SRC_URI = " \
    file://sw-description \
    file://update-counter.lua \
"

COMPATIBLE_MACHINE = "beaglebone-yocto"

# A bundle is not a rootfs: <recipe>-beaglebone-yocto.swu, not the default
# <recipe>-beaglebone-yocto.rootfs.swu.
IMAGE_NAME_SUFFIX = ""

# The rootfs for the inactive slot, zstd-compressed (sw-description says so,
# and SWUpdate decompresses it while it writes the slot).
# IMAGE_DEPENDS, SWUPDATE_IMAGES and do_swuimage come from meta-swupdate's
# swupdate class, which oelint-adv does not know.
HOCKEY_OTA_IMAGE = "hockey-ota-image"
# nooelint: oelint.vars.mispell
IMAGE_DEPENDS = "${HOCKEY_OTA_IMAGE}"
# nooelint: oelint.vars.mispell.unknown
SWUPDATE_IMAGES = "${HOCKEY_OTA_IMAGE}"
# nooelint: oelint.vars.mispell.unknown
SWUPDATE_IMAGES_FSTYPES[hockey-ota-image] = ".rootfs.ext4.zst"

# The keys (SWUPDATE_CMS_*, SWUPDATE_AES_FILE, from the bbb-swupdate
# fragment) are paths outside any layer: rebuild the bundle when they change.
# nooelint: oelint.vars.mispell.unknown
do_swuimage[file-checksums] += " \
    ${SWUPDATE_CMS_CERT}:True \
    ${SWUPDATE_CMS_KEY}:True \
    ${SWUPDATE_AES_FILE}:True \
"

# $hockey_sha256(<file>) in sw-description: the SHA-256 of an artifact, used
# as the version of the bootloader files. hockey-boot-ok writes the same hash
# of the file on the boot partition into /run/sw-versions, so
# install-if-different only writes the files that changed. Called by the
# swupdate class, with the folder of the collected artifacts.
def hockey_sha256(d, artifacts, filename):
    import hashlib
    h = hashlib.sha256()
    with open(os.path.join(artifacts, filename), "rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()
