# OTA (hockey-ota override): add the watchdog applet, which hockey-boot-ok
# starts once a boot is confirmed.

FILESEXTRAPATHS:prepend:hockey-ota := "${THISDIR}/files:"

SRC_URI:append:hockey-ota = " file://watchdog.cfg"
