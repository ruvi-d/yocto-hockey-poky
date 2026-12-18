# nooelint: oelint.vars.outofcontext
IMAGE_FEATURES:append:poky = " ssh-server-dropbear"

# BBB network flashing: gzip'd wic for U-Boot gzwrite, and the recovery
# U-Boot that snagrecover loads
IMAGE_FSTYPES:append:beaglebone-yocto = " wic.gz"
EXTRA_IMAGEDEPENDS:append:beaglebone-yocto = " u-boot-recovery"
