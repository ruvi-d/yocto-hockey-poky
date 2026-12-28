SUMMARY = "/init of the bbb-flasher initramfs"
DESCRIPTION = "Mounts the kernel filesystems, fetches the flash script named \
               by bbbflash.url= on the kernel command line over HTTP, and runs \
               it. Halts with NETFLASH-FAIL if it can't. Only for \
               bbb-flasher-initramfs."
HOMEPAGE = "https://github.com/ruvi-d/bbb-flasher"
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://init;beginline=2;endline=2;md5=b2dccaa94b3629a08bfb4f983cad6f89"

SRC_URI = "file://init"

S = "${UNPACKDIR}"

do_install() {
    install -m 0755 ${S}/init ${D}/init
}

FILES:${PN} += "/init"
# busybox: sh, wget, mount, dd, md5sum, stat, sync, reboot. zstd: the image.
# bmaptool and blkdiscard: the flash script writes only the blocks in the
# image's bmap, after zeroing the eMMC with TRIM.
RDEPENDS:${PN} = "bmaptool busybox util-linux-blkdiscard zstd"
