SUMMARY = "BBB flasher initramfs"
DESCRIPTION = "Small busybox initramfs that bbb-flasher's netflash.scr boots \
               with the machine kernel. Its /init fetches a flash script from \
               the host over HTTP, which streams the image onto the eMMC. \
               Deployed under recovery/flasher/ by bbb-flasher-boot."
HOMEPAGE = "https://github.com/ruvi-d/bbb-flasher"
LICENSE = "MIT"

PACKAGE_INSTALL = "bbb-flasher-init busybox zstd"

# Nothing from IMAGE_FEATURES / EXTRA_IMAGE_FEATURES, no kernel, no locales,
# no recommended packages: just what /init and the flash script use.
IMAGE_FEATURES = ""
IMAGE_LINGUAS = ""
PACKAGE_EXCLUDE = "kernel-image-*"
NO_RECOMMENDATIONS = "1"

# The kernel (linux-yocto) has RD_ZSTD; U-Boot passes it as a raw initrd.
IMAGE_FSTYPES = "cpio.zst"
# Link name bbb-flasher-initramfs-${MACHINE}.cpio.zst, without ".rootfs".
IMAGE_NAME_SUFFIX = ""

inherit core-image

IMAGE_ROOTFS_SIZE = "8192"
IMAGE_ROOTFS_EXTRA_SPACE = "0"

COMPATIBLE_MACHINE = "beaglebone-yocto"
