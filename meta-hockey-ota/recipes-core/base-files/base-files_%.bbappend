# OTA (hockey-ota override): mount the shared data partition (eMMC p4) at
# /data, the only partition updates never write. See README-OTA.md.
#
# It has to be in the image's own fstab: the update bundles carry the rootfs
# built by the image, not the copy wic writes into the factory .wic.zst.
# Pass 0: the image has no fsck for it. No "nofail": busybox mount passes it
# to the kernel, and ext4 rejects it ("Unknown parameter 'nofail'"), so
# /data never mounted. It isn't needed either: a failed mount in sysvinit's
# mountall (busybox "mount -a") only logs, so a board whose data partition
# is damaged still boots (and so still takes an update).
# hockey-ota is the override of the bbb-ota build (bbb-swupdate fragment),
# which oelint-adv does not know as a distro or machine one.
# nooelint: oelint.func.specific
do_install:append:hockey-ota() {
    install -d -m 0755 ${D}/data
    printf '%s\n' '/dev/mmcblk1p4       /data                ext4       defaults,noatime         0  0' \
        >> ${D}${sysconfdir}/fstab
}
