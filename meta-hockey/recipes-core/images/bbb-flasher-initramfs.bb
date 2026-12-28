SUMMARY = "BBB flasher initramfs"
DESCRIPTION = "Small busybox initramfs that bbb-flasher's netflash.scr boots \
               with the flasher kernel (linux-yocto-flasher). Its /init \
               fetches a flash script from the host over HTTP, which streams \
               the image onto the eMMC. Copied into bbb-recovery/flasher/ by \
               bbb-recovery."
HOMEPAGE = "https://github.com/ruvi-d/bbb-flasher"
LICENSE = "MIT"

# bmaptool and blkdiscard let the flash script write only the blocks that hold
# data. bmaptool brings in Python, which is most of the size of this image.
PACKAGE_INSTALL = "bbb-flasher-init bmaptool busybox util-linux-blkdiscard zstd"

# Nothing from IMAGE_FEATURES / EXTRA_IMAGE_FEATURES, no kernel, no locales,
# no recommended packages: just what /init and the flash script use.
IMAGE_FEATURES = ""
IMAGE_LINGUAS = ""
PACKAGE_EXCLUDE = "kernel-image-*"
NO_RECOMMENDATIONS = "1"

# The kernel (linux-yocto-flasher) has RD_ZSTD; U-Boot passes it as a raw initrd.
IMAGE_FSTYPES = "cpio.zst"
# Link name bbb-flasher-initramfs-${MACHINE}.cpio.zst, without ".rootfs".
IMAGE_NAME_SUFFIX = ""

inherit core-image

COMPATIBLE_MACHINE = "beaglebone-yocto"
