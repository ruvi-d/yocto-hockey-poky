SUMMARY = "BBB OTA bundle: rootfs and bootloader"
DESCRIPTION = "Signed and encrypted .swu for SWUpdate: hockey-ota-image's \
               rootfs for the inactive slot, plus MLO, u-boot.img and \
               boot.scr for the boot partition, each written only if it \
               differs from the one there. The bootloader is not A/B, so a \
               power cut while it is written can need bbb-flasher. Use \
               hockey-update-rootfs when the bootloader has not changed. See \
               README-OTA.md."

require hockey-update.inc

# The bootloader files, as u-boot deploys them (boot.scr with the hockey-ota
# override, from the u-boot bbappend).
# nooelint: oelint.vars.mispell
IMAGE_DEPENDS += "virtual/bootloader"
# nooelint: oelint.vars.mispell.unknown
SWUPDATE_IMAGES += "MLO u-boot.img boot.scr"
