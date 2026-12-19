SUMMARY = "BBB OTA bundle: rootfs only"
DESCRIPTION = "Signed and encrypted .swu for SWUpdate: hockey-ota-image's \
               rootfs (with its kernel and device trees) for the inactive \
               slot. Leaves the bootloader alone. The usual bundle; \
               hockey-update also carries the bootloader. See README-OTA.md."

require hockey-update.inc
