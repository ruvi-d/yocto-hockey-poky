SUMMARY = "BBB recovery files for bbb-flasher"
DESCRIPTION = "Builds everything bbb-flasher needs to write an image to the \
               BeagleBone Black eMMC, in recovery/ in the deploy directory: \
               the recovery U-Boot (u-boot-recovery, which deploys there \
               itself), and in recovery/flasher/ the flasher kernel \
               (linux-yocto-flasher), the BeagleBone Black device tree and \
               bbb-flasher-initramfs. It does not depend on any image: \
               bbb-flasher can write any image's wic.zst. Deploy only, never \
               installed in an image."
HOMEPAGE = "https://github.com/ruvi-d/bbb-flasher"
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COREBASE}/meta/COPYING.MIT;md5=3da9cfbcb788c80a0384361b4de20420"

COMPATIBLE_MACHINE = "beaglebone-yocto"
PACKAGE_ARCH = "${MACHINE_ARCH}"
INHIBIT_DEFAULT_DEPS = "1"

inherit deploy nopackages

do_configure[noexec] = "1"
do_compile[noexec] = "1"
do_install[noexec] = "1"

# Where linux-yocto-flasher deploys (its KERNEL_PACKAGE_NAME).
FLASHER_KERNEL_DIR = "${DEPLOY_DIR_IMAGE}/flasher-kernel"
FLASHER_DTB = "am335x-boneblack.dtb"
FLASHER_INITRAMFS = "bbb-flasher-initramfs-${MACHINE}.cpio.zst"

# The files bbb-flasher's stage.sh expects in <recovery-dir>/flasher/.
# install dereferences the deploy dir's symlinks.
do_deploy() {
    install -d ${DEPLOYDIR}/recovery/flasher
    install -m 0644 ${FLASHER_KERNEL_DIR}/${KERNEL_IMAGETYPE} ${DEPLOYDIR}/recovery/flasher/zImage
    install -m 0644 ${FLASHER_KERNEL_DIR}/${FLASHER_DTB} ${DEPLOYDIR}/recovery/flasher/${FLASHER_DTB}
    install -m 0644 ${DEPLOY_DIR_IMAGE}/${FLASHER_INITRAMFS} ${DEPLOYDIR}/recovery/flasher/initramfs.cpio.zst
}
do_deploy[depends] += " \
    u-boot-recovery:do_deploy \
    linux-yocto-flasher:do_deploy \
    bbb-flasher-initramfs:do_image_complete \
"

addtask deploy after do_compile before do_build
