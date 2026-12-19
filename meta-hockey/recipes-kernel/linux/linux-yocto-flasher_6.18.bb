# nooelint: oelint.var.mandatoryvar.HOMEPAGE,oelint.var.mandatoryvar.LICENSE
# LICENSE and HOMEPAGE come from the required upstream recipe, which
# oelint-adv cannot follow into another layer.
SUMMARY = "Linux kernel for the BBB flasher"
DESCRIPTION = "linux-yocto built with flasher.cfg, booted with \
               bbb-flasher-initramfs to write the eMMC. A second kernel next \
               to the production one, so that the flasher's config (LEDs, \
               built-in network and eMMC) stays out of the production kernel \
               and the flasher does not change when that kernel does. Deploy \
               only, to ${DEPLOY_DIR_IMAGE}/flasher-kernel/; bbb-recovery \
               copies it into bbb-recovery/flasher/."

# oelint-adv cannot resolve this path, which is in openembedded-core.
# nooelint: oelint.file.requirenotfound
require recipes-kernel/linux/linux-yocto_${PV}.bb

# Not "kernel": kernel.bbclass then builds in this recipe's WORKDIR instead of
# work-shared, and deploys to ${DEPLOY_DIR_IMAGE}/${KERNEL_PACKAGE_NAME}/, so
# this never clashes with the production kernel. bbb-recovery's
# FLASHER_KERNEL_DIR uses this name: keep the two in step.
KERNEL_PACKAGE_NAME = "flasher-kernel"
# bbb-recovery copies zImage, whatever the machine's KERNEL_IMAGETYPE.
KERNEL_IMAGETYPE = "zImage"
# Never a candidate for the machine's kernel.
PROVIDES:remove = "virtual/kernel"

# Install in no image: no packages, no module tarball.
inherit nopackages
MODULE_TARBALL_DEPLOY = "0"

# uname -r and the boot banner tell it apart from the production kernel.
LINUX_VERSION_EXTENSION = "-yocto-flasher"

COMPATIBLE_MACHINE = "beaglebone-yocto"
# From meta-yocto-bsp's linux-yocto_6.18.bbappend, which applies only to
# linux-yocto. Keep in step with it if it changes for beaglebone-yocto.
KMACHINE:beaglebone-yocto = "beaglebone"

# Found in linux-yocto-flasher/ (${BPN}) by the default FILESPATH.
SRC_URI += "file://flasher.cfg"

# No devupstream variant (linux-yocto's BBCLASSEXTEND).
BBCLASSEXTEND = ""
