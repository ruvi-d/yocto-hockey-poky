# OTA (hockey-ota override): keep the SSH host key on the shared data
# partition, so that updates and rollbacks do not change it. A key in
# /etc/dropbear would be lost with the slot at the next update.
#
# hockey-ota-image.post-install.sh makes the key when bbb-flasher flashes the
# board. If it is missing, dropbear's init script makes it at boot, in the
# same place: /data is mounted (S03) before dropbear starts (S10).
# oelint-adv does not know the hockey-ota override: it is this layer's, from
# the bbb-swupdate fragment.
# nooelint: oelint.func.specific
do_install:append:hockey-ota() {
    printf '%s\n' '' '# On the data partition, so the host key survives updates' \
        'DROPBEAR_RSAKEY_DIR="/data/dropbear"' >> ${D}${sysconfdir}/default/dropbear
}
