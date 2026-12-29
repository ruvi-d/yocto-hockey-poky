# nooelint: oelint.var.mandatoryvar.HOMEPAGE,oelint.var.mandatoryvar.LICENSE
# LICENSE and HOMEPAGE come from the required upstream recipe, which
# oelint-adv cannot follow into another layer.
SUMMARY = "BBB recovery U-Boot for network eMMC flashing"
DESCRIPTION = "U-Boot loaded to RAM by snagrecover over USB. It fetches \
               netflash.scr over DHCP/TFTP and runs it, which boots the \
               flasher (linux-yocto-flasher + bbb-flasher-initramfs) to write \
               the eMMC. It is only deployed, under u-boot-recovery/, and never \
               installed in an image. bbb-recovery copies it into \
               bbb-recovery/recovery/."

# oelint-adv cannot resolve this path, which is in openembedded-core.
# nooelint: oelint.file.requirenotfound
require recipes-bsp/u-boot/u-boot_${PV}.bb

# Deploy-only: do not compete with u-boot for virtual/bootloader.
PROVIDES = ""

# The patch is ours and not for upstream (Upstream-Status: Inappropriate),
# so it has no Signed-off-by.
# nooelint: oelint.file.patchsignedoff
SRC_URI += "file://recovery.cfg \
            file://0001-am33xx-bind-the-USB-Ethernet-gadget-in-SPL-only.patch"

# The patches in u-boot_${PV}.bb's SRC_URI live next to that recipe, which is
# in another layer, so this recipe has to add that directory to its search path.
# nooelint: oelint.vars.fileextrapaths,oelint.vars.outofcontext
FILESEXTRAPATHS:prepend := "${COREBASE}/meta/recipes-bsp/u-boot/files:"

COMPATIBLE_MACHINE = "beaglebone-yocto"

# Install and package nothing, so its /boot files never clash with u-boot's
# in a sysroot or an image. nopackages drops the do_package* tasks.
inherit nopackages
SYSROOT_DIRS:remove = "/boot"

do_install() {
    :
}

# Deploy only what snagrecover needs, in a subdirectory, so the production
# MLO and u-boot.img from the u-boot recipe are left alone.
do_deploy() {
    install -d ${DEPLOYDIR}/u-boot-recovery
    install -m 0644 ${B}/spl/u-boot-spl.bin ${DEPLOYDIR}/u-boot-recovery/u-boot-spl.bin
    install -m 0644 ${B}/u-boot.img ${DEPLOYDIR}/u-boot-recovery/u-boot.img
}
