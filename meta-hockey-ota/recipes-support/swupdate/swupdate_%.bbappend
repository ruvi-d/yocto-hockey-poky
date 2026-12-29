# OTA (hockey-ota override): SWUpdate built for the BBB A/B updates, with
# files/hockey-ota/defconfig in place of meta-swupdate's: U-Boot environment,
# hawkBit (suricatta), signed (CMS) and encrypted bundles, zstd, Lua scripts,
# and no web server. files/ is only added to the search path with the
# hockey-ota override, and defconfig is in files/hockey-ota/, which
# FILESOVERRIDES also only searches with it, so other builds keep
# meta-swupdate's defconfig.
#
# Its command line (slot selection, keys) and /etc/swupdate.cfg are in
# hockey-ota-base.

FILESEXTRAPATHS:prepend:hockey-ota := "${THISDIR}/files:"
