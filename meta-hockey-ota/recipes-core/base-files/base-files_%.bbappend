# OTA (hockey-ota override): mount the shared data partition (eMMC p4) at
# /data, the only partition updates never replace.
#
# It has to be in the image's own fstab: the update bundles carry the rootfs
# built by the image, not the copy wic writes into the factory .wic.zst.
# oelint-adv does not know the hockey-ota override: it is this layer's, from
# the bbb-swupdate fragment.
# nooelint: oelint.func.specific
do_install:append:hockey-ota() {
    install -d -m 0755 ${D}/data
    printf '%s\n' '/dev/mmcblk1p4       /data                ext4       defaults,noatime         0  0' \
        >> ${D}${sysconfdir}/fstab
}
