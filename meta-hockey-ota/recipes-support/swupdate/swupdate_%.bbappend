# OTA (hockey-ota override): SWUpdate built for the BBB A/B updates, with
# files/hockey-ota/defconfig in place of meta-swupdate's: U-Boot environment,
# hawkBit (suricatta), signed (CMS) and encrypted bundles, zstd, Lua scripts,
# and no web server. FILESOVERRIDES only searches files/hockey-ota/ with the
# hockey-ota override, so other builds keep meta-swupdate's defconfig.
#
# Its command line (slot selection, keys) and /etc/swupdate.cfg are in
# hockey-ota-base. See README-OTA.md.
#
# hockey-ota is the override of the bbb-ota build (bbb-swupdate fragment),
# which oelint-adv does not know as a distro or machine one.
# nooelint: oelint.vars.noncoreoverride
FILESEXTRAPATHS:prepend := "${THISDIR}/files:"
