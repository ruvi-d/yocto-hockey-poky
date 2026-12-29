# OTA (hockey-ota override): add the watchdog applet, which hockey-boot-ok
# starts once a boot is confirmed, and the ntpd applet (client only), which
# hockey-ntp starts. files/ is only added to the search path with the
# hockey-ota override, and the .cfg files are in files/hockey-ota/, which
# FILESOVERRIDES also only searches with it.

FILESEXTRAPATHS:prepend:hockey-ota := "${THISDIR}/files:"

SRC_URI:append:hockey-ota = " \
    file://ntpd.cfg \
    file://watchdog.cfg \
"
