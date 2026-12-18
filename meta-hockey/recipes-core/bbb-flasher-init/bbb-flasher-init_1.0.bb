SUMMARY = "/init of the bbb-flasher initramfs"
DESCRIPTION = "Mounts the kernel filesystems, fetches the flash script named \
               by bbbflash.url= on the kernel command line over HTTP, and runs \
               it. Halts with NETFLASH-FAIL if it can't. Only for \
               bbb-flasher-initramfs."
HOMEPAGE = "https://github.com/ruvi-d/bbb-flasher"
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COREBASE}/meta/COPYING.MIT;md5=3da9cfbcb788c80a0384361b4de20420"

SRC_URI = "file://init"

S = "${UNPACKDIR}"

do_install() {
    install -m 0755 ${S}/init ${D}/init
}

FILES:${PN} = "/init"
# busybox: sh, wget, mount, dd, md5sum, sync, reboot. zstd: the image stream.
RDEPENDS:${PN} = "busybox zstd"
