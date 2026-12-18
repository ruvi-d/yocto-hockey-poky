# nooelint: oelint.var.mandatoryvar.SRC_URI
# Nothing to fetch: do_deploy only copies what other recipes deployed.
SUMMARY = "BBB recovery files for bbb-flasher"
DESCRIPTION = "Collects everything bbb-flasher needs to write an image to the \
               BeagleBone Black eMMC into one folder, bbb-recovery/ in the \
               deploy directory: the recovery U-Boot (u-boot-recovery) in \
               recovery/, and the flasher kernel (linux-yocto-flasher), the \
               BeagleBone Black device tree and bbb-flasher-initramfs in \
               flasher/. It does not depend on any image: bbb-flasher can \
               write any image's wic.zst. Deploy only, never installed in an \
               image."
HOMEPAGE = "https://github.com/ruvi-d/bbb-flasher"
LICENSE = "MIT"
# With no sources there is no file of its own to checksum, so use the
# common MIT text.
# nooelint: oelint.var.licenseremotefile
LIC_FILES_CHKSUM = "file://${COREBASE}/meta/COPYING.MIT;md5=3da9cfbcb788c80a0384361b4de20420"

COMPATIBLE_MACHINE = "beaglebone-yocto"
PACKAGE_ARCH = "${MACHINE_ARCH}"
INHIBIT_DEFAULT_DEPS = "1"

inherit deploy nopackages

do_configure[noexec] = "1"
do_compile[noexec] = "1"
do_install[noexec] = "1"

# Where the parts are deployed.
UBOOT_RECOVERY_DIR = "${DEPLOY_DIR_IMAGE}/u-boot-recovery"
# linux-yocto-flasher's KERNEL_PACKAGE_NAME.
FLASHER_KERNEL_DIR = "${DEPLOY_DIR_IMAGE}/flasher-kernel"
FLASHER_DTB = "am335x-boneblack.dtb"
FLASHER_INITRAMFS = "bbb-flasher-initramfs-${MACHINE}.cpio.zst"

# ${DEPLOY_DIR_IMAGE}/bbb-recovery/, the folder to hand to bbb-flasher:
#   recovery/  u-boot-spl.bin u-boot.img                    (loaded over USB)
#   flasher/   zImage am335x-boneblack.dtb initramfs.cpio.zst  (booted over TFTP)
# Only this recipe writes there, so the folder is always complete. install
# dereferences the deploy dir's symlinks.
do_deploy() {
    out=${DEPLOYDIR}/bbb-recovery
    install -d $out/recovery $out/flasher
    install -m 0644 ${UBOOT_RECOVERY_DIR}/u-boot-spl.bin $out/recovery/u-boot-spl.bin
    install -m 0644 ${UBOOT_RECOVERY_DIR}/u-boot.img $out/recovery/u-boot.img
    install -m 0644 ${FLASHER_KERNEL_DIR}/${KERNEL_IMAGETYPE} $out/flasher/zImage
    install -m 0644 ${FLASHER_KERNEL_DIR}/${FLASHER_DTB} $out/flasher/${FLASHER_DTB}
    install -m 0644 ${DEPLOY_DIR_IMAGE}/${FLASHER_INITRAMFS} $out/flasher/initramfs.cpio.zst
}
do_deploy[depends] += " \
    u-boot-recovery:do_deploy \
    linux-yocto-flasher:do_deploy \
    bbb-flasher-initramfs:do_image_complete \
"

addtask deploy after do_compile before do_build
