# boot.scr for the BBB OTA build: boot rootfs slot A (mmcblk1p2) or B
# (mmcblk1p3) from the eMMC, kernel and device tree included.
# Variables, in the environment (eMMC boot1, two copies):
#   hockey_slot        a or b: the slot to boot. SWUpdate sets it after an update.
#   upgrade_available  1 after an update, until Linux (hockey-boot-ok) confirms
#                      the boot. While it is 1, U-Boot counts boots in bootcount.
#   bootlimit          3: past it, U-Boot runs altbootcmd, which sets
#                      hockey_rollback and runs this script again.
#   ustate             SWUpdate's update state, reported to hawkBit:
#                      1 installed, 2 confirmed, 3 failed (rolled back).
#                      4 after a local install: nothing to report.

setenv hockey_save 0

# An environment saved before these existed (they are in the default one).
if test -z "${bootlimit}"; then
    setenv bootlimit 3
    setenv hockey_save 1
fi
if test -z "${altbootcmd}"; then
    setenv altbootcmd "setenv hockey_rollback 1; run bootcmd"
    setenv hockey_save 1
fi

# The new slot failed bootlimit times: go back to the other one, and tell
# SWUpdate (which tells hawkBit) that the update failed.
if test "${hockey_rollback}" = "1"; then
    echo "hockey-ota: slot ${hockey_slot} did not boot, rolling back"
    if test "${hockey_slot}" = "b"; then
        setenv hockey_slot a
    else
        setenv hockey_slot b
    fi
    setenv hockey_rollback
    setenv upgrade_available 0
    setenv bootcount 0
    if test "${ustate}" != "4"; then
        setenv ustate 3
    fi
    setenv hockey_save 1
fi

if test "${hockey_slot}" = "b"; then
    setenv hockey_part 3
else
    setenv hockey_slot a
    setenv hockey_part 2
fi

# A slot with no kernel cannot boot (never written, or a broken update):
# use the other one. Right after an update this is a rollback, as above, so
# that hockey-boot-ok does not confirm the old slot as the update.
if test ! -e mmc 1:${hockey_part} /boot/zImage; then
    echo "hockey-ota: no /boot/zImage in slot ${hockey_slot}, trying the other slot"
    if test "${hockey_slot}" = "b"; then
        setenv hockey_slot a
        setenv hockey_part 2
    else
        setenv hockey_slot b
        setenv hockey_part 3
    fi
    if test "${upgrade_available}" = "1"; then
        echo "hockey-ota: the update left no kernel, rolling back"
        setenv upgrade_available 0
        setenv bootcount 0
        if test "${ustate}" != "4"; then
            setenv ustate 3
        fi
    fi
    setenv hockey_save 1
fi

if test "${hockey_save}" = "1"; then
    setenv hockey_save
    saveenv
fi
setenv hockey_save

echo "hockey-ota: booting slot ${hockey_slot} (mmc 1:${hockey_part})"
run findfdt
# omap_wdt.early_enable: without it, the (built-in) omap_wdt driver stops the
# watchdog U-Boot started when it probes, and a hang never resets the board.
# watchdog.open_timeout: the kernel stops feeding the watchdog if nothing opens
# it in that time (hockey-boot-ok starts busybox watchdog).
# panic: reboot 10 s after a kernel panic (the default is to halt).
setenv bootargs "console=ttyS0,115200n8 root=/dev/mmcblk1p${hockey_part} rootfstype=ext4 rootwait rw hockey.slot=${hockey_slot} omap_wdt.early_enable=1 watchdog.open_timeout=180 panic=10"
load mmc 1:${hockey_part} ${loadaddr} /boot/zImage && load mmc 1:${hockey_part} ${fdtaddr} /boot/${fdtfile} && bootz ${loadaddr} - ${fdtaddr}

# Only reached if the kernel could not be loaded or started. Reset: after an
# update the boot counter then leads to the rollback above.
echo "hockey-ota: cannot boot slot ${hockey_slot}, resetting"
sleep 5
reset
