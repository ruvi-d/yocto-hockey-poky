SUMMARY = "Device-side scripts and configuration for the BBB OTA updates"
DESCRIPTION = "SWUpdate's configuration (/etc/swupdate.cfg, generated from \
               the HOCKEY_HAWKBIT_* variables) and command line (slot \
               selection, keys), hockey-boot-ok (confirms the first boot \
               after an update, writes /run/sw-versions, starts the \
               watchdog), hockey-grow-data (grows /data on first boot), \
               hockey-ntp (sets the clock from NTP, and saves it to /data), \
               and /etc/hockey-ota-version. See README-OTA.md."
HOMEPAGE = "https://github.com/ruvi-d/yocto-hockey-poky"
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://hockey-boot-ok;beginline=2;endline=2;md5=b2dccaa94b3629a08bfb4f983cad6f89"

# update-rc.d.bbclass handles one script per package; link them all here, as
# initscripts does.
DEPENDS = "update-rc.d-native"

SRC_URI = " \
    file://hockey-boot-ok \
    file://hockey-grow-data \
    file://hockey-ntp \
    file://hockey-ntp-synced \
    file://09-hockey-swupdate-args \
    file://swupdate.cfg.in \
    file://swupdate-suricatta.cfg.in \
    file://timestamp \
"

S = "${UNPACKDIR}"

# The scripts name the BBB eMMC partitions.
COMPATIBLE_MACHINE = "beaglebone-yocto"
PACKAGE_ARCH = "${MACHINE_ARCH}"

do_install() {
    install -d ${D}${sysconfdir}/init.d
    install -m 0755 ${S}/hockey-boot-ok ${D}${sysconfdir}/init.d/hockey-boot-ok
    install -m 0755 ${S}/hockey-grow-data ${D}${sysconfdir}/init.d/hockey-grow-data
    # After mountall (S03) and checkroot (S05), so /data is mounted and / rw.
    update-rc.d -r ${D} hockey-grow-data start 07 S .
    # Before swupdate (S70), which reads /run/sw-versions and ustate.
    update-rc.d -r ${D} hockey-boot-ok start 65 2 3 4 5 .

    # The clock, for the hawkBit server's certificate: after hockey-boot-ok,
    # which must not wait for the network, and before swupdate.
    install -m 0755 ${S}/hockey-ntp ${D}${sysconfdir}/init.d/hockey-ntp
    update-rc.d -r ${D} hockey-ntp start 66 2 3 4 5 .
    install -d ${D}${sbindir}
    install -m 0755 ${S}/hockey-ntp-synced ${D}${sbindir}/hockey-ntp-synced
    install -d ${D}${sysconfdir}/default
    install -m 0644 ${S}/timestamp ${D}${sysconfdir}/default/timestamp
    echo 'NTP_SERVERS="${HOCKEY_NTP_SERVERS}"' > ${D}${sysconfdir}/default/hockey-ntp

    # swupdate.sh sources /etc/swupdate/conf.d/* as well as its own conf.d.
    install -d ${D}${sysconfdir}/swupdate/conf.d
    install -m 0644 ${S}/09-hockey-swupdate-args ${D}${sysconfdir}/swupdate/conf.d/

    echo "${HOCKEY_OTA_VERSION}" > ${D}${sysconfdir}/hockey-ota-version

    # /etc/swupdate.cfg (libconfig); the suricatta section, which makes the
    # device poll hawkBit, only if HOCKEY_HAWKBIT_URL is set.
    cfg=${D}${sysconfdir}/swupdate.cfg
    sed -e 's|@VERSION@|${HOCKEY_OTA_VERSION}|' ${S}/swupdate.cfg.in > $cfg
    if [ -n "${HOCKEY_HAWKBIT_URL}" ]; then
        cafile="/@CAFILE@/d"
        if [ -n "${HOCKEY_HAWKBIT_CAFILE}" ]; then
            install -m 0644 ${HOCKEY_HAWKBIT_CAFILE} ${D}${sysconfdir}/swupdate/hawkbit-ca.pem
            cafile='s|@CAFILE@|cafile = "${sysconfdir}/swupdate/hawkbit-ca.pem";|'
        fi
        nocheckcert="/@NOCHECKCERT@/d"
        if [ "${HOCKEY_HAWKBIT_NOCHECKCERT}" = "1" ]; then
            nocheckcert='s|@NOCHECKCERT@|nocheckcert = true;|'
        fi
        sed -e 's|@URL@|${HOCKEY_HAWKBIT_URL}|' \
            -e 's|@TENANT@|${HOCKEY_HAWKBIT_TENANT}|' \
            -e 's|@POLLDELAY@|${HOCKEY_HAWKBIT_POLLDELAY}|' \
            -e "$cafile" -e "$nocheckcert" \
            ${S}/swupdate-suricatta.cfg.in >> $cfg
    fi
}
do_install[file-checksums] += "${@'${HOCKEY_HAWKBIT_CAFILE}:True' if d.getVar('HOCKEY_HAWKBIT_CAFILE') else ''}"

# sfdisk, partx and resize2fs for hockey-grow-data; fw_printenv/fw_setenv;
# openssl for the device's key and certificate request (hawkbit.sh enroll);
# busybox for sha256sum, mount, mktemp, and watchdog and ntpd (busybox bbappend).
RDEPENDS:${PN} = " \
    busybox \
    e2fsprogs-resize2fs \
    libubootenv-bin \
    openssl-bin \
    util-linux-partx \
    util-linux-sfdisk \
"
