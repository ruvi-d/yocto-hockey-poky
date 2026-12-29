# OTA (hockey-ota override): add the watchdog applet, which hockey-boot-ok
# starts once a boot is confirmed. files/ is only added to the search path
# with the hockey-ota override, and watchdog.cfg is in files/hockey-ota/,
# which FILESOVERRIDES also only searches with it.

FILESEXTRAPATHS:prepend:hockey-ota := "${THISDIR}/files:"

SRC_URI:append:hockey-ota = " file://watchdog.cfg"
