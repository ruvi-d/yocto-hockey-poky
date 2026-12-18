SUMMARY = "BBB recovery U-Boot for network eMMC flashing"
DESCRIPTION = "U-Boot loaded to RAM by snagrecover (USB or UART). It fetches \
netflash.scr over DHCP/TFTP and runs it to write the eMMC. It is only \
deployed, under recovery/, and never installed in an image."

require recipes-bsp/u-boot/u-boot_${PV}.bb

# Upstream u-boot_${PV}.bb patches live next to that recipe.
FILESEXTRAPATHS:prepend := "${COREBASE}/meta/recipes-bsp/u-boot/files:"

# Deploy-only: do not compete with u-boot for virtual/bootloader, and install
# and package nothing, so its /boot files never clash with u-boot's in a
# sysroot or an image.
PROVIDES = ""
PACKAGES = ""
RDEPENDS:${PN} = ""
SYSROOT_DIRS:remove = "/boot"
do_install() {
    :
}

COMPATIBLE_MACHINE = "beaglebone-yocto"

SRC_URI += "file://recovery.cfg"

# Deploy only what snagrecover needs, in a subdirectory, so the production
# MLO and u-boot.img from the u-boot recipe are left alone.
do_deploy() {
    install -d ${DEPLOYDIR}/recovery
    install -m 0644 ${B}/spl/u-boot-spl.bin ${DEPLOYDIR}/recovery/u-boot-spl.bin
    install -m 0644 ${B}/u-boot.img ${DEPLOYDIR}/recovery/u-boot.img
}
