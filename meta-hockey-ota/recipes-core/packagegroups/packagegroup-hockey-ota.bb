SUMMARY = "Device side of the BBB SWUpdate A/B OTA updates"
DESCRIPTION = "Everything hockey-ota-image adds to core-image-minimal for \
               OTA updates: SWUpdate and its client, the U-Boot environment \
               tools and layout, the boot confirmation and data partition \
               scripts with the tools they use, and the bundle keys. See \
               README-OTA.md."
HOMEPAGE = "https://github.com/ruvi-d/yocto-hockey-poky"
LICENSE = "MIT"

# u-boot-env holds fw_env.config and the default environment
# (/etc/u-boot-initial-env) that SWUpdate and fw_setenv start from.
PACKAGE_ARCH = "${MACHINE_ARCH}"

inherit packagegroup

RDEPENDS:${PN} = " \
    e2fsprogs-resize2fs \
    hockey-ota-base \
    hockey-ota-keys \
    libubootenv-bin \
    swupdate \
    swupdate-client \
    u-boot-env \
    util-linux-partx \
    util-linux-sfdisk \
"
