SUMMARY = "BBB flasher boot files for bbb-flasher"
DESCRIPTION = "Collects the machine kernel, the BeagleBone Black device tree \
               and bbb-flasher-initramfs into recovery/flasher/ in the deploy \
               directory, next to the recovery U-Boot. bbb-flasher's \
               netflash.scr boots them to write the eMMC. Deploy only, never \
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

FLASHER_DTB = "am335x-boneblack.dtb"
FLASHER_INITRAMFS = "bbb-flasher-initramfs-${MACHINE}.cpio.zst"

# The files bbb-flasher's stage.sh expects in <recovery-dir>/flasher/.
# install dereferences the deploy dir's symlinks.
do_deploy() {
    install -d ${DEPLOYDIR}/recovery/flasher
    install -m 0644 ${DEPLOY_DIR_IMAGE}/${KERNEL_IMAGETYPE} ${DEPLOYDIR}/recovery/flasher/zImage
    install -m 0644 ${DEPLOY_DIR_IMAGE}/${FLASHER_DTB} ${DEPLOYDIR}/recovery/flasher/${FLASHER_DTB}
    install -m 0644 ${DEPLOY_DIR_IMAGE}/${FLASHER_INITRAMFS} ${DEPLOYDIR}/recovery/flasher/initramfs.cpio.zst
}
do_deploy[depends] += "virtual/kernel:do_deploy bbb-flasher-initramfs:do_image_complete"

addtask deploy after do_compile before do_build
