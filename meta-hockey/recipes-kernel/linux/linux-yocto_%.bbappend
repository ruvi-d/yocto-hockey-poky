# BeagleBone Black: drive the four USR LEDs. The board's device tree
# describes them (gpio-leds, with heartbeat/mmc0/cpu0/mmc1 default triggers),
# but the beaglebone BSP config leaves the LED class out, so Linux couldn't
# light them. bbb-flasher's flash script uses them to show running / OK /
# FAIL, and the production image gets the usual BBB activity LEDs.
# nooelint: oelint.vars.fileextrapaths
FILESEXTRAPATHS:prepend:beaglebone-yocto := "${THISDIR}/files:"
SRC_URI:append:beaglebone-yocto = " file://bbb-leds.cfg"
