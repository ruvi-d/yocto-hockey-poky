# On qemu, runqemu configures networking via the kernel "ip=" argument, which
# publishes the DNS servers in /proc/net/pnp (resolv.conf format) but nothing
# writes /etc/resolv.conf. Point resolv.conf at /proc/net/pnp instead of an
# empty file.
# The /var paths are the literal text of upstream's volatiles file, not paths
# in ${D}. qemuall is a core override, which oelint-adv flags because it is not
# Yocto Project compatible; changing the core qemu machines is the point here.
# nooelint: oelint.vars.pathhardcode.localstatedir,oelint.vars.noncoreoverride
do_install:append:qemuall() {
    sed -i -e 's@^f root root 0644 /var/run/resolv.conf none$@l root root 0644 /var/run/resolv.conf /proc/net/pnp@' \
        ${D}${sysconfdir}/default/volatiles/00_core
    grep -q '^l root root 0644 /var/run/resolv.conf /proc/net/pnp$' ${D}${sysconfdir}/default/volatiles/00_core
}
