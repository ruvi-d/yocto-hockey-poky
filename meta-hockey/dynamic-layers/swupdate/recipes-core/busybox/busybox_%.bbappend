# OTA (hockey-ota override): add the watchdog applet, which hockey-boot-ok
# starts once a boot is confirmed. See README-OTA.md.
#
# hockey-ota is the override of the bbb-ota build (bbb-swupdate fragment),
# which oelint-adv does not know as a distro or machine one.
# nooelint: oelint.vars.noncoreoverride
FILESEXTRAPATHS:prepend := "${THISDIR}/files:"

SRC_URI:append:hockey-ota = " file://watchdog.cfg"
