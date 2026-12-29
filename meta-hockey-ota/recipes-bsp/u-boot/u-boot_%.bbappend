# OTA (bbb-ota config, hockey-ota override): the environment moves to the
# eMMC boot1 hardware partition, U-Boot counts boots after an update, and
# boot.scr on the boot partition boots slot A or B.
# As in this layer's other bbappends, files/ is only added to the search path
# with the hockey-ota override, and the files are in files/hockey-ota/, which
# FILESOVERRIDES also only searches with it. SRC_URI only lists them with it
# too, so other builds keep the stock U-Boot. u-boot-recovery is not
# affected: bbappends match recipe file names, and it only requires this
# recipe's file.

FILESEXTRAPATHS:prepend:hockey-ota := "${THISDIR}/files:"

SRC_URI:append:hockey-ota = " \
    file://hockey-ota.cfg \
    file://boot.cmd \
    file://fw_env.config \
"

# Compile boot.cmd into boot.scr (mkimage -T script) and deploy it, for the
# image's boot partition and for the hockey-update-full bundle.
UBOOT_ENV:hockey-ota = "boot"
UBOOT_ENV_SUFFIX:hockey-ota = "scr"
