# oelint-adv only allows IMAGE_FEATURES in files that define an image, and does
# not count a bbappend to one.
# nooelint: oelint.vars.outofcontext
IMAGE_FEATURES:append:poky = " ssh-server-dropbear"
