# OTA (bbb-ota config, hockey-ota override): the environment moves to the
# eMMC boot1 hardware partition, U-Boot counts boots after an update, and
# boot.scr on the boot partition boots slot A or B. See README-OTA.md.
#
# The files are in files/hockey-ota/, which FILESOVERRIDES only searches
# with the hockey-ota override, and SRC_URI only lists them with it, so other
# builds keep the stock U-Boot. u-boot-recovery is not affected: bbappends
# match recipe file names, and it only requires this recipe's file.
#
# hockey-ota is the override of the bbb-ota build (bbb-swupdate fragment),
# which oelint-adv does not know as a distro or machine one.
# nooelint: oelint.vars.noncoreoverride
FILESEXTRAPATHS:prepend := "${THISDIR}/files:"

SRC_URI:append:hockey-ota = " \
    file://hockey-ota.cfg \
    file://boot.cmd \
    file://fw_env.config \
"

# Compile boot.cmd into boot.scr (mkimage -T script) and deploy it, for the
# image's boot partition and for the hockey-update bundle.
UBOOT_ENV:hockey-ota = "boot"
UBOOT_ENV_SUFFIX:hockey-ota = "scr"
