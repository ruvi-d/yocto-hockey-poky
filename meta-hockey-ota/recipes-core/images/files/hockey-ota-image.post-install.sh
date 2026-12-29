#!/bin/sh
# SPDX-License-Identifier: MIT
#
# Post-install script of hockey-ota-image for bbb-flasher: the per-board setup
# that can't be in the image.
#
# Give it to bbb-flasher's stage.sh after the image. The flasher runs it with
# its busybox sh once the image is written and verified, with
# BBBFLASH_EMMC=/dev/mmcblkN. If it fails, so does the flash. The flasher
# unmounts what is mounted here.
#
# To add a step, write a function and call it from the list at the end. In a
# step:
#  - $ROOT is rootfs_a (p2), read-only, with the data partition (p4) on
#    $ROOT/data. Put files on /data: both slots see it, and updates do not
#    replace it. A rootfs slot is replaced by the next update.
#  - in_image runs commands with the image's own programs.
#  - Any command that fails stops the script and fails the flash (set -e).
#    So call steps on a line of their own: in "step || ..." or "if step",
#    sh ignores failures inside the step. If a step is optional, end the
#    commands in it that may fail with "|| log ...".

set -eu

: "${BBBFLASH_EMMC:?not set: run by bbb-flasher only}"
ROOT=/tmp/rootfs

log() { echo "post-install: $*"; }

mount_image() {
	mkdir -p "$ROOT"
	mount -t ext4 -o ro "${BBBFLASH_EMMC}p2" "$ROOT"
	mount -t ext4 "${BBBFLASH_EMMC}p4" "$ROOT/data"
	mount -o bind /dev "$ROOT/dev"
}

# Runs the shell commands on stdin in a chroot of the image. They have no
# input of their own, and stop at the first one that fails.
in_image() {
	commands="$(cat)"
	PATH=/sbin:/bin:/usr/sbin:/usr/bin chroot "$ROOT" /bin/sh -euc "$commands" < /dev/null
}

# --- steps ------------------------------------------------------------------

# Generates the board's own SSH host key, so that the first boot doesn't have
# to. Same variables, defaults and file name as /etc/init.d/dropbear.
generate_ssh_host_key() {
	log "generating the SSH host key"
	in_image <<'EOF'
DROPBEAR_RSAKEY_DIR=/etc/dropbear
DROPBEAR_RSAKEY_ARGS=
. /etc/default/dropbear
case "$DROPBEAR_RSAKEY_DIR" in
/data/*) ;;
*)
	echo "post-install: this image keeps its SSH host key in $DROPBEAR_RSAKEY_DIR, not on /data" >&2
	exit 1
	;;
esac
key="$DROPBEAR_RSAKEY_DIR/dropbear_rsa_host_key"
mkdir -p "$DROPBEAR_RSAKEY_DIR"
# shellcheck disable=SC2086 # the arguments are meant to be split
dropbearkey -t rsa -f "$key" $DROPBEAR_RSAKEY_ARGS
[ -s "$key" ]
EOF
}

# --- run them, in this order -----------------------------------------------

mount_image
generate_ssh_host_key
