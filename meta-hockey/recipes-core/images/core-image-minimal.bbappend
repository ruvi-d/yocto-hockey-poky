# nooelint: oelint.vars.outofcontext
IMAGE_FEATURES:append:poky = " ssh-server-dropbear"

# BBB network flashing: bbb-flasher writes the machine's default wic.zst, so
# no extra image type is needed. Build the recovery U-Boot that snagrecover
# loads, and the flasher kernel + initramfs it boots (both under recovery/).
EXTRA_IMAGEDEPENDS:append:beaglebone-yocto = " u-boot-recovery bbb-flasher-boot"
