SUMMARY = "BBB image with SWUpdate A/B OTA updates"
DESCRIPTION = "core-image-minimal with an SSH server, plus SWUpdate and what \
               the A/B update scheme needs on the device: the U-Boot \
               environment tools, the boot confirmation and data partition \
               scripts, and the keys that verify and decrypt the bundles. \
               Its .wic.zst is the factory image for the eMMC (bbb-flasher); \
               its .ext4.zst is the rootfs the hockey-update-os and \
               hockey-update-full bundles carry"
LICENSE = "MIT"

# oelint-adv cannot resolve this path, which is in openembedded-core.
# nooelint: oelint.file.requirenotfound
require recipes-core/images/core-image-minimal.bb

# meta-hockey's core-image-minimal.bbappend does not apply to a recipe that
# requires core-image-minimal.bb, so repeat it.
# nooelint: oelint.vars.outofcontext
IMAGE_FEATURES += "ssh-server-dropbear"

IMAGE_INSTALL += "packagegroup-hockey-ota"

# The slot artifact for the bundles. jffs2 is of no use here.
IMAGE_FSTYPES += "ext4.zst"
IMAGE_FSTYPES:remove = "jffs2.zst"

# A/B layout, found next to this recipe (WKS_SEARCH_PATH starts with THISDIR).
WKS_FILE = "beaglebone-yocto-ab.wks"
# Only the bootloader goes on the boot partition: the kernel and device trees
# are in each slot's /boot.
IMAGE_BOOT_FILES = "MLO u-boot.img boot.scr"

# The rootfs fills its 1 GiB slot (--fixed-size 1024 in the .wks), in the
# factory image and in the bundles alike, so an update never leaves a smaller
# filesystem in the slot than the factory flash did. The bundles carry it
# zstd-compressed, so the free space costs little to download.
IMAGE_ROOTFS_SIZE = "1048576"
IMAGE_ROOTFS_EXTRA_SPACE = "0"
IMAGE_ROOTFS_MAXSIZE = "1048576"

# The post-install script for bbb-flasher, which generates the SSH host key at
# flash time. Deployed next to the .wic.zst, to be given to bbb-flasher's
# stage.sh with it. Image recipes do not unpack SRC_URI, so take it straight
# from the layer.
HOCKEY_POST_INSTALL := "${THISDIR}/files/hockey-ota-image.post-install.sh"
deploy_post_install() {
    install -m 0644 ${HOCKEY_POST_INSTALL} ${IMGDEPLOYDIR}/${IMAGE_LINK_NAME}.post-install.sh
}
IMAGE_POSTPROCESS_COMMAND += "deploy_post_install"
do_image_complete[file-checksums] += "${HOCKEY_POST_INSTALL}:True"

COMPATIBLE_MACHINE = "beaglebone-yocto"
