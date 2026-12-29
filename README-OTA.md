# OTA updates for the BeagleBone Black (`bbb-ota`)

The `bbb-ota` build configuration adds over-the-air updates to the BeagleBone
Black with [SWUpdate](https://sbabic.github.io/swupdate/).

- **A/B root filesystems.** The update is written to the slot that is not
  running. The board switches to it only after the whole install has
  succeeded, and rolls back on its own if the new slot does not boot.
- **One shared data partition** (`/data`), for everything that must outlive
  an update (application data, the SSH host key). Updates never replace it;
  the only part of an update that writes to it is the bundle's post-install
  script, to migrate data.
- **Signed and encrypted bundles** (`.swu`): a CMS signature over the
  bundle's description, and AES-256 encryption of the description and
  every file in the bundle.
- **Updates from a self-hosted [Eclipse hawkBit](https://eclipse.dev/hawkbit/)
  server**, through SWUpdate's built-in hawkBit client ("suricatta"), or
  locally with `swupdate-client`. SWUpdate's web server is not built. For
  setting up the server, see
  [bbb-fwu-server](https://github.com/ruvi-d/bbb-fwu-server).
- **An optional U-Boot update**, in a second bundle.
- **sysvinit**, like the rest of the poky builds here.

Contents:

1. [Overview](#1-overview)
2. [Partition layout and `/data`](#2-partition-layout-and-data)
3. [Boot flow and rollback](#3-boot-flow-and-rollback)
4. [One-time setup](#4-one-time-setup)
5. [Building](#5-building)
6. [Factory install](#6-factory-install)
7. [Building and deploying an update](#7-building-and-deploying-an-update)
8. [The U-Boot update option](#8-the-u-boot-update-option)
9. [Signing and encryption](#9-signing-and-encryption)
10. [Troubleshooting](#10-troubleshooting)
11. [Where things are](#11-where-things-are)

## 1. Overview

```
 build host                         hawkBit server              BeagleBone Black
 ----------                         --------------              ----------------
 bitbake hockey-update-os      -->  distribution set  <-- poll --  swupdate -u (suricatta)
   (signed, encrypted .swu)         (one .swu)        -- .swu -->    verify, decrypt,
                                                                     write inactive slot,
                                                                     run update-counter.lua,
                                                                     set hockey_slot, reboot
                                                      <- result --  next boot: confirm or
                                                                     roll back, report
```

| Part | What it does |
|---|---|
| `hockey-ota-image` | The factory image (`.wic.zst`) and the root filesystem that goes into bundles (`.ext4.zst`). core-image-minimal plus an SSH server, SWUpdate and the scripts below. |
| `hockey-update-os` | Bundle with the root filesystem only. Use it for routine updates. |
| `hockey-update-full` | Bundle with the root filesystem **and** the bootloader (MLO, u-boot.img, boot.scr), each written only if it changed. See [section 8](#8-the-u-boot-update-option). |
| U-Boot (`boot.scr`) | Boots slot A or B and counts failed boots after an update. |
| `hockey-boot-ok` | Init script: confirms a good boot after an update and starts the watchdog. |
| `hockey-ntp` | Init script: sets the clock from NTP with busybox `ntpd`, before SWUpdate starts. |
| `swupdate` | Daemon, started by sysvinit (`/etc/init.d/swupdate`). Polls hawkBit if a server is set, and takes local installs from `swupdate-client`. |

What is A/B and what is not:

| | A/B? | Notes |
|---|---|---|
| Root filesystem, kernel, device tree | Yes | The kernel and DTB are in each slot's `/boot`. |
| `/data` | No, shared | Never replaced by an update. Of the update, only the post-install script writes to it. |
| MLO, u-boot.img, boot.scr | **No** | One copy on the boot partition. The AM335x boot ROM has no fallback to a second copy. |
| U-Boot environment | Two copies | Kept twice (redundant) in the eMMC boot1 hardware partition, so a power cut while saving it leaves the other copy intact. |

All OTA changes to shared recipes (u-boot, busybox, base-files, swupdate) are
in bbappends in the `meta-hockey-ota` layer, which only the `bbb-ota`
configuration adds. They also act only with the `hockey-ota` override, which
only that layer's `meta-hockey-ota/bbb-swupdate` fragment turns on.

## 2. Partition layout and `/data`

The eMMC (`/dev/mmcblk1` in Linux, `mmc 1` in U-Boot):

| Partition | Label | FS | Size | Contents | Written by updates |
|---|---|---|---|---|---|
| `mmcblk1p1` | `boot` | vfat | 32 MiB | MLO, u-boot.img, boot.scr | Only by `hockey-update-full`, and only the files that changed |
| `mmcblk1p2` | `rootfs_a` | ext4 | 1 GiB | Slot A | When running from B |
| `mmcblk1p3` | `rootfs_b` | ext4 | 1 GiB | Slot B | When running from A |
| `mmcblk1p4` | `data` | ext4 | 128 MiB, then grown | `/data` | Never replaced; only the post-install script writes to it |
| `mmcblk1boot1` | (hardware partition) | raw | 2 × 128 KiB used | U-Boot environment, two copies | Only the env variables (see below) |

The layout is `meta-hockey-ota/recipes-core/images/beaglebone-yocto-ab.wks`.
The factory image writes the same root filesystem into both slots, so either
one boots.

The root filesystem is a fixed 1 GiB (`IMAGE_ROOTFS_SIZE` in
`hockey-ota-image.bb`): an update writes the whole `.ext4` image into its
slot, so it can never be larger than the partition. The build fails if the
image outgrows it. Changing the slot size needs a new layout, and so a
factory reflash.

### The `/data` contract

- `/data` is the only place whose contents survive an update. Keep databases,
  configuration made on the device, logs to keep, and so on, there.
- Everything else on the root filesystem is replaced by the next update, and
  after a rollback the board runs the other slot, which has its own copy.
- Both slots use the same `/data`. After an update, the new software must read
  data the old one wrote; after a rollback, the old software must still read
  what the new one wrote. Version data formats and migrate them with care.
- `/data` is mounted from `/etc/fstab` (`/dev/mmcblk1p4 /data ext4
  defaults,noatime`), set up by the `base-files` bbappend.
- On first boot, `hockey-grow-data` grows the partition and its file system
  to the end of the eMMC, once (marker file `/data/.hockey-grown`).
- `/data/dropbear` holds the SSH host key, so that updates and rollbacks do not
  change it. bbb-flasher makes it with the image's post-install script (see
  [section 6](#6-factory-install)); if it is missing, dropbear makes it at boot.
- `/data/hockey/update-count` is written by the placeholder post-install
  script, `update-counter.lua` (see [section 7](#7-building-and-deploying-an-update)).
- `/data/hockey/timestamp` is the last known time, see [The clock](#the-clock).
- `/data/hockey/tls/device.pem` is the board's own key and certificate for hawkBit
  (see [Logging in to hawkBit](#logging-in-to-hawkbit)). Only root can read it.

## 3. Boot flow and rollback

### Environment variables

U-Boot keeps its environment in the eMMC **boot1 hardware partition**, two
copies of 128 KiB (`CONFIG_ENV_REDUNDANT`). Linux reads and writes it with
`fw_printenv` / `fw_setenv` (libubootenv, `/etc/fw_env.config`). Writing an
image to the eMMC user area does not touch it.

| Variable | Set by | Meaning |
|---|---|---|
| `hockey_slot` | SWUpdate (bundle `bootenv`), boot.scr on rollback, hockey-boot-ok if U-Boot booted the other slot | `a` or `b`: the slot to boot. Unset means `a`. |
| `upgrade_available` | SWUpdate (`1`), hockey-boot-ok and boot.scr (`0`) | `1` from an update until its first good boot is confirmed. |
| `bootcount` | U-Boot, SWUpdate, hockey-boot-ok | Boots since the update. U-Boot counts only while `upgrade_available=1` (`CONFIG_BOOTCOUNT_ENV`). |
| `bootlimit` | Default env | `3`. |
| `altbootcmd` | Default env | Runs instead of `bootcmd` once `bootcount` > `bootlimit`: sets `hockey_rollback=1` and runs boot.scr. |
| `ustate` | SWUpdate, hockey-boot-ok, boot.scr | Update state, which SWUpdate reports to hawkBit when it starts and then resets to `0` (also if hawkBit has no active action): `1` installed from hawkBit, not yet confirmed; `2` confirmed by hockey-boot-ok (SWUpdate's "testing" state, reported as success); `3` rolled back by boot.scr, or marked failed by hockey-boot-ok when the board did not boot the updated slot (reported as failure); `4` after a local install, which has nothing to report. While it is `1`, SWUpdate ignores new updates from hawkBit. |
| `recovery_status` | SWUpdate | `in_progress` during an install, `failed` after a failed one, unset after a successful one. Informational only: boot.scr does not use it. |

### A normal boot

1. The boot ROM loads MLO, then u-boot.img, from the boot partition.
2. U-Boot starts the watchdog (60 s), loads the environment from boot1, and
   runs `bootcmd`: `load mmc 1:1 ${loadaddr} boot.scr && source ${loadaddr}`.
3. `boot.scr` (`meta-hockey-ota/recipes-bsp/u-boot/files/hockey-ota/boot.cmd`):
   - handles a pending rollback (below);
   - maps `hockey_slot` to a partition (a → p2, b → p3); if that slot has no
     `/boot/zImage`, uses the other one, and right after an update
     (`upgrade_available=1`) rolls back as below (`ustate=3`);
   - loads `zImage` and the DTB from that slot's `/boot`, and boots with
     `root=/dev/mmcblk1pN hockey.slot=<a|b> omap_wdt.early_enable=1
     watchdog.open_timeout=180 panic=10`.
4. The kernel keeps the watchdog running (`omap_wdt.early_enable=1`; without
   it the driver would stop it) and feeds it until something opens it, for at
   most 180 s. A kernel panic reboots after 10 s (`panic=10`).
5. sysvinit: `hockey-grow-data` (S07, first boot only), then at S65
   `hockey-boot-ok`:
   - writes `/run/sw-versions` (the SHA-256 of MLO, u-boot.img and boot.scr
     on the boot partition, and the image version), which SWUpdate uses to
     skip bootloader files that have not changed;
   - runs the health check, a placeholder: `/data` is mounted and writable.
     Add the application's own checks there;
   - after an update (`upgrade_available=1`): if the board runs a slot other
     than `hockey_slot`, marks the update failed (`ustate` 1 → 3) instead of
     confirming it; otherwise, if the check passed, confirms the boot
     (`upgrade_available=0 bootcount=0`, and `ustate` 1 → 2); if it failed,
     reboots;
   - starts busybox `watchdog` (feeds every 10 s, resets after 60 s without).
6. At S66, `hockey-ntp` starts busybox `ntpd` and waits up to 30 s for it to
   set the clock ([below](#the-clock)).
7. At S70, `swupdate` starts. Its arguments come from
   `/etc/swupdate/conf.d/09-hockey-swupdate-args`, which reads `hockey.slot`
   from the kernel command line and selects the other slot as the target:
   `-e stable,copy-b` when running from A, `-e stable,copy-a` from B.

### The clock

The BBB has no RTC battery: after a power-up its clock is wrong, and a server
certificate can look "not yet valid". So `hockey-ntp` sets it from the servers in
`HOCKEY_NTP_SERVERS` (default `pool.ntp.org`; on the device, in
`/etc/default/hockey-ntp`). The board needs to reach one on UDP port 123.

- `ntpd` keeps running, and keeps trying if there is no answer. The boot goes
  on after 30 s, and SWUpdate retries by itself until the server's certificate
  is accepted.
- At the first sync of each boot, `hockey-ntp-synced` saves the time to
  `/data/hockey/timestamp`, and so does a clean shutdown. The next boot, of
  either slot, starts from there (`/etc/default/timestamp`, read by
  `bootmisc.sh`), so the clock can be behind but not years off if NTP does not
  answer.
- Before the first sync ever, or after a reflash, it starts from the image's
  reproducible rootfs timestamp, 2018-03-09.
- NTP is not authenticated. Someone on the network can move the clock, but
  cannot make the board accept a bundle you did not sign.

### An update

1. SWUpdate receives a `.swu`, from hawkBit or `swupdate-client`. It checks the
   signature of `sw-description`, decrypts it, and checks the hardware
   (`-H beaglebone-black:1.0`).
2. It streams the root filesystem into the inactive slot, decompressing and
   decrypting on the way, and checks its SHA-256.
3. `hockey-update-full` only: it writes MLO, u-boot.img and boot.scr where their
   hash differs from `/run/sw-versions`.
4. It runs `update-counter.lua`, which increments `/data/hockey/update-count`.
   If the script fails, the update fails here, before the slot switch.
5. Last, it writes the environment: `hockey_slot=<new>`,
   `upgrade_available=1`, `bootcount=0`, and `ustate=1` (`4` for a local install).
6. It runs the post-update command, `/sbin/reboot`.

A failure, or a power cut, at any step before 5 leaves the environment as it
was: the board keeps booting the old slot.

### Rollback

After the reboot, U-Boot counts every boot of the new slot in `bootcount`.

- The new slot boots and passes the health check: `hockey-boot-ok` confirms
  it. Done; SWUpdate reports success to hawkBit (`ustate=2`).
- The new slot fails the health check: `hockey-boot-ok` reboots.
- The kernel or init hangs: the watchdog resets the board, at most 180 s
  after the kernel starts (or 60 s in U-Boot).
- The kernel panics (for example, it cannot mount the root file system): it
  reboots after 10 s.
- The new slot has no `/boot/zImage`: `boot.scr` rolls back at once, on the
  first boot.
- The kernel cannot be loaded: `boot.scr` resets after 5 s.

When `bootcount` goes past `bootlimit` (3), U-Boot runs `altbootcmd`;
`boot.scr` then switches `hockey_slot` back, clears `upgrade_available` and
`bootcount`, sets `ustate=3`, saves the environment, and boots the old slot.
There, SWUpdate reports the update to hawkBit as failed.

A health check failure on a board that was **not** just updated only logs: there
is no known-good slot to go back to, and rebooting would only loop.

## 4. One-time setup

### Build configuration

```sh
./setup.sh bbb-ota
```

This creates `bitbake-builds/hockey-bbb-ota`. Besides poky's layers and
meta-hockey, it has `meta-openembedded/meta-oe` (which meta-swupdate needs)
and `meta-swupdate`, both pinned in `hockey-poky.conf.json`, and the
`meta-hockey-ota` layer from this repo. Its fragments are `distro/poky`,
`machine/beaglebone-yocto` and `meta-hockey-ota/bbb-swupdate`
(`meta-hockey-ota/conf/fragments/bbb-swupdate.conf`, which has the defaults
for all the variables below).

### Keys

```sh
meta-hockey-ota/scripts/hockey-ota-keys.sh
```

This creates development keys in `keys/hockey-ota/` at the repo root. Git
ignores that folder, and it is outside `bitbake-builds/`, so it survives a dev
container rebuild. The script never overwrites a key. It keeps `ca.cert.pem`
once `ca.key.pem` has been moved offline, and stops with an error if
`signing.cert.pem` was not issued by `ca.cert.pem`. To make new keys, move
the old folder away first (and see [section 9](#9-signing-and-encryption)
about what that does to boards in the field).

| File | Used by | Purpose |
|---|---|---|
| `ca.key.pem` | Only to issue signing certificates | CA private key. Keep it offline once the signing certificate exists. |
| `ca.cert.pem` | Device (`/etc/swupdate/ca.cert.pem`, `-k`) | Trust anchor for bundle signatures. |
| `signing.key.pem`, `signing.cert.pem` | Build (`SWUPDATE_CMS_KEY`, `SWUPDATE_CMS_CERT`) | Sign `sw-description`. |
| `aes-build.key` | Build (`SWUPDATE_AES_FILE`) | AES-256 key and IV, as `key=` and `iv=` lines. |
| `aes-device.key` | Device (`/etc/swupdate/aes.key`, `-K`, mode 0400) | The same key and IV, as `<key> <iv>` on one line. |
| `hawkbit-ca.pem` | Device (`/etc/swupdate/hawkbit-ca.pem`, `HOCKEY_HAWKBIT_CAFILE`) | CA certificate of the hawkBit server's HTTPS. Not made by the script: copy it from the server. Not related to `ca.cert.pem`. |

To keep them elsewhere, set `HOCKEY_KEYS_DIR` in `local.conf`. The
`hockey-ota-keys` recipe, which puts `ca.cert.pem` and the AES key in the
image, and the bundle recipes stop with an error if a key is missing.
`hockey-ota-keys` sets `SSTATE_SKIP_CREATION = "1"`, and meta-swupdate's class
does the same for the bundles' `do_swuimage`, so the keys never land in the shared
sstate cache.

### `local.conf`

In `bitbake-builds/hockey-bbb-ota/build/conf/local.conf`:

```
# The version of the image and its bundles. Bump it for every update.
HOCKEY_OTA_VERSION = "0.1.0"

# Where the board gets the time from. The default needs internet access.
#HOCKEY_NTP_SERVERS = "pool.ntp.org"

# The hawkBit server (agree on these with whoever runs it). Leave
# HOCKEY_HAWKBIT_URL unset for local installs only.
HOCKEY_HAWKBIT_URL = "https://10.0.0.1"
HOCKEY_HAWKBIT_TENANT = "DEFAULT"
HOCKEY_HAWKBIT_POLLDELAY = "300"
# For a server certificate from a private CA: its CA certificate, on the
# build host (in the dev container, so keep it inside this repo). It is
# installed as /etc/swupdate/hawkbit-ca.pem.
HOCKEY_HAWKBIT_CAFILE = "${HOCKEY_KEYS_DIR}/hawkbit-ca.pem"
# Or, in the lab only, skip the certificate check:
#HOCKEY_HAWKBIT_NOCHECKCERT = "1"
```

The URL, tenant and CA certificate come from the server's setup
(`./hawkbit.sh local-conf` and `./hawkbit.sh ca-cert`): see
[bbb-fwu-server](https://github.com/ruvi-d/bbb-fwu-server). With that server the
URL must be `https://`: its HTTP port only redirects.

`hockey-boot-ok` confirms an update without contacting the server, so an update
with a wrong URL or CA certificate is not rolled back. Try such a change on one
board first.

Each device identifies itself to hawkBit as
`bbb-<eth0 MAC address without colons>`, for example `bbb-a0f6fd123456`.

### Logging in to hawkBit

SWUpdate shows the server a certificate that only this
board has. It can't be in the image, which is the same for all boards. The server's
`./hawkbit.sh enroll <board's IP address>` makes it, over SSH, in
`/data/hockey/tls/device.pem`: the key, made on the board, and the certificate.

- Enroll a board after every factory install, which wipes `/data`. Until then SWUpdate
  can't poll, but retries at every polling time, and local installs work.

## 5. Building

From a BitBake terminal of the `hockey-bbb-ota` workspace (or after sourcing
`bitbake-builds/hockey-bbb-ota/build/init-build-env`):

```sh
bitbake hockey-ota-image       # factory image
bitbake hockey-update-os       # rootfs-only bundle
bitbake hockey-update-full     # rootfs + bootloader bundle
bitbake bbb-recovery           # once, for bbb-flasher
```

Each bundle recipe builds `hockey-ota-image` first, so building a bundle is
enough after a change. The outputs are in
`bitbake-builds/hockey-bbb-ota/build/tmp/deploy/images/beaglebone-yocto/`:

| File | What it is |
|---|---|
| `hockey-ota-image-beaglebone-yocto.rootfs.wic.zst` (+ `.wic.bmap`) | Factory image for the whole eMMC (or an SD card). |
| `hockey-ota-image-beaglebone-yocto.rootfs.post-install.sh` | Post-install script for bbb-flasher: generates the board's SSH host key. |
| `hockey-ota-image-beaglebone-yocto.rootfs.ext4.zst` | The root filesystem that goes into the bundles. |
| `hockey-update-os-beaglebone-yocto.swu` | Rootfs-only bundle (a link to the versioned file). |
| `hockey-update-full-beaglebone-yocto.swu` | Rootfs + bootloader bundle. |
| `MLO`, `u-boot.img`, `boot.scr` | The bootloader files. |
| `bbb-recovery/` | For bbb-flasher. |

## 6. Factory install

Flash `hockey-ota-image-beaglebone-yocto.rootfs.wic.zst` to the eMMC with
[bbb-flasher](https://github.com/ruvi-d/bbb-flasher), as for the `bbb` build
(see the main [README.md](README.md#flashing-the-emmc-over-ethernet)).

Give bbb-flasher's `stage.sh` the post-install script as well, after the image:

```sh
D=<this repo>/bitbake-builds/hockey-bbb-ota/build/tmp/deploy/images/beaglebone-yocto
./stage.sh $D/bbb-recovery/recovery $D/bbb-recovery/flasher \
    $D/hockey-ota-image-beaglebone-yocto.rootfs.wic.zst \
    $D/hockey-ota-image-beaglebone-yocto.rootfs.post-install.sh
```

After writing the image, the flasher runs it to generate the board's SSH host
key in `/data/dropbear`, and prints the key's fingerprint on the console.
Without it (or from an SD card), dropbear generates the key on the first boot.
Every reflash makes a new key.

A board installed before the key moved to `/data` has it in `/etc/dropbear`, in
its slot. Its first update to an image with this change makes a new key on
`/data`, so SSH clients see a changed host key that one time.

The U-Boot environment in the boot1 hardware partition **survives** a
reflash, so a board that already ran OTA keeps its old `hockey_slot`,
`upgrade_available` and `ustate`. bbb-flasher has been updated to clear it.
The instructions to do it manually are as follows.

```sh
echo 0 > /sys/block/mmcblk1boot1/force_ro
dd if=/dev/zero of=/dev/mmcblk1boot1 bs=128k count=2 conv=fsync
echo 1 > /sys/block/mmcblk1boot1/force_ro
reboot
```

or at the U-Boot prompt (press a key during the boot countdown):
`env default -a; saveenv; reset`.

On the first boot (serial console, 115200 baud):

- U-Boot prints a bad CRC warning for the empty environment and uses the
  default one. That is expected; the first `fw_setenv` writes it.
- `hockey-ota: booting slot a (mmc 1:2)`.
- `hockey-grow-data` grows `/data`.

Then enroll the board, so that it can log in to hawkBit
([Logging in to hawkBit](#logging-in-to-hawkbit)).

Check from the board (`root`, no password):

```sh
fw_printenv hockey_slot bootlimit upgrade_available   # hockey_slot is unset (= a) until the first update
cat /proc/cmdline                                     # ... hockey.slot=a ...
df -h /data
cat /run/sw-versions
ps | grep swupdate                                    # with a hawkBit URL: swupdate ... -u -i bbb-...
```

## 7. Building and deploying an update

### Build the bundle

1. Make the change (a recipe, a package in the image, a file in a layer).
2. Bump `HOCKEY_OTA_VERSION` in `local.conf`, for example to `0.2.0`. The
   version is what hawkBit and `/etc/hockey-ota-version` show, and it goes into
   `sw-description`. SWUpdate here does not refuse a lower or equal version,
   but a new version for every bundle keeps them apart.
3. Build the bundle:

   ```sh
   bitbake hockey-update-os   # or hockey-update-full, with the bootloader
   ```

4. The bundle is
   `tmp/deploy/images/beaglebone-yocto/hockey-update-os-beaglebone-yocto.swu`.

### Check a bundle on the build host

A `.swu` is a cpio archive:

```sh
cpio -it < hockey-update-os-beaglebone-yocto.swu
```

lists `sw-description` and `sw-description.sig` (the CMS signature) first,
then `hockey-ota-image-beaglebone-yocto.rootfs.ext4.zst`, the bootloader files
(`hockey-update-full` only) and
`update-counter.lua`. All but the signature are
encrypted. To look inside, extract the bundle into an empty folder, decrypt
`sw-description` with the build key, and check the signature, which covers
the decrypted text:

```sh
K=/path/to/yocto-hockey-poky/keys/hockey-ota
mkdir swu && cd swu
cpio -id < /path/to/hockey-update-os-beaglebone-yocto.swu
openssl enc -d -aes-256-cbc -in sw-description -out sw-description.plain \
    -K "$(sed -n 's/^key=//p' $K/aes-build.key)" -iv "$(sed -n 's/^iv=//p' $K/aes-build.key)"
openssl cms -verify -binary -inform DER -in sw-description.sig \
    -content sw-description.plain -CAfile $K/ca.cert.pem -purpose smimesign -out /dev/null
```

Each file's `sha256` in `sw-description` is the hash of the file as it is
stored in the bundle (encrypted), and `ivt` is its IV.

### Deploy locally (no server)

Copy the bundle to the board and install it through the running daemon:

```sh
scp tmp/deploy/images/beaglebone-yocto/hockey-update-os-beaglebone-yocto.swu root@<board>:/data/
ssh root@<board>
swupdate-client -v -p /data/hockey-update-os-beaglebone-yocto.swu
rm /data/hockey-update-os-beaglebone-yocto.swu   # after the install, or after the reboot
```

- `swupdate-client` hands the bundle to the `swupdate` daemon, which already
  has the right slot, keys and hardware arguments. `-p` asks it to run the
  post-update command, `/sbin/reboot`, if the install succeeds; without it
  the new slot is used at the next reboot.
- `-d` does a dry run: it checks the signature, decryption and hashes without
  writing anything.
- Put the bundle in `/data`, not `/tmp`: `/tmp` is in RAM, which is small on
  the BBB. The root filesystem is streamed into its slot, so the space needed
  is just the bundle itself.
- Don't run `swupdate -i` by hand while the daemon is running; if you do,
  pass the same arguments as `/etc/swupdate/conf.d/09-hockey-swupdate-args`.

### Deploy through hawkBit

1. Upload the `.swu` as the one artifact of a new software module, and put
   the module into a distribution set (UI, or the Management API from CI):
   1. create the software module, of type `os` for a `hockey-update-os`
      bundle (root filesystem only) or `full` for a `hockey-update-full`
      bundle (root filesystem and bootloader), so that a bootloader update
      is visible as such;
   2. upload the `.swu` as its only artifact. The file name must end in
      `.swu`: the device skips any other artifact;
   3. create a distribution set, of a type that takes exactly one module of
      either type, containing the module.

   Name and version the module and the set after `HOCKEY_OTA_VERSION` (for
   example `0.2.0`), the version the device reports.
2. Assign the distribution set to a target (`bbb-<mac>`) or start a rollout.
   For a rollout, use groups with an error threshold, for example 1 device,
   then 10%, then the rest, so it stops when a group's error rate exceeds the
   threshold. Roll out `hockey-update-full` bundles more slowly, with a
   smaller first group: the bootloader is not A/B, and a board whose
   bootloader update fails cannot roll back and needs a reflash. Use the
   `forced` or `soft` action type (the device installs at once with either),
   and no maintenance window: outside one, the device closes the action as
   a success ("Skipped Update") without installing anything.
3. Within `HOCKEY_HAWKBIT_POLLDELAY` seconds (or the server's polling time),
   the device downloads and installs the bundle, reports "installed", and
   reboots.
4. On the next boot, SWUpdate reports the result: success after
   `hockey-boot-ok` confirmed the new slot, or failure after a rollback. The
   action in hawkBit then closes. Leave the server's action timeouts long
   enough for a reboot, and for up to 4 boots during a rollback.

### Confirm the result on the board

```sh
cat /etc/hockey-ota-version             # the new version
fw_printenv hockey_slot upgrade_available bootcount ustate
                                        # the other slot, 0, 0, and ustate 2 (0 once
                                        # reported to hawkBit, 4 after a local install)
grep -o 'hockey.slot=.' /proc/cmdline
cat /data/hockey/update-count           # one more than before
```

### The post-install script

`meta-hockey-ota/recipes-core/bundles/files/update-counter.lua`
is a placeholder. Its `postinst()` runs after the files are written and
before the slot switch, and increments `/data/hockey/update-count`. Replace
or extend it with real migration steps. Things to know:

- It runs on the **old** slot's software (the one doing the install), with
  the new slot not mounted.
- Returning `false` fails the update: the board stays on the old slot, and
  hawkBit gets a failure.
- Anything it changes in `/data` stays even if the new slot is later rolled
  back.

## 8. The U-Boot update option

`hockey-update-full` adds MLO, u-boot.img and boot.scr to the bundle. Each
one has `install-if-different`: SWUpdate compares its SHA-256 with the one in
`/run/sw-versions` (read from the boot partition at boot) and writes only the
files that changed. A bundle built without a bootloader change writes none of
them. Each file is written with `atomic-install`: to a temporary file, then
renamed over the old one.

Use it only when the bootloader really needs to change, and use
`hockey-update-os` the rest of the time. The bootloader is **not** A/B:

- The AM335x boot ROM loads MLO from the boot partition and has no second
  copy to fall back to.
- A power cut between the MLO and u-boot.img renames, file system corruption
  of the vfat partition, or a new U-Boot that does not work, can leave a board
  that does not boot. A rollback does not help, because the bootloader is
  shared by both slots.
- Recovery is a reflash with bbb-flasher, which loads its own U-Boot over USB
  and does not depend on what is on the eMMC.

Keep the U-Boot environment settings (`CONFIG_ENV_*` in
`meta-hockey-ota/recipes-bsp/u-boot/files/hockey-ota/hockey-ota.cfg`)
the same in every U-Boot you ship: a U-Boot that looks for its environment
elsewhere loses the slot and update state. The same goes for
`/etc/fw_env.config` in the images.

Before shipping a bootloader update, test it on a board, including a reflash
of that board with bbb-flasher.

## 9. Signing and encryption

| | Protects against | How |
|---|---|---|
| Signature | Installing a bundle not built by you, or one modified after the build | `sw-description` is signed with CMS (`signing.key.pem`); the device checks it against `ca.cert.pem`. `sw-description` holds the SHA-256 of every file in the bundle, so the files are covered too. |
| Encryption | Reading the bundle's contents (root filesystem, scripts) while it is stored on the server or in transit | AES-256-CBC with one key, and a new IV for each file. `sw-description` is encrypted too. |

Limitations:

- **The AES key is a plain file on each device** (`/etc/swupdate/aes.key`,
  readable only by root). The BBB has no practical secure key store. Anyone with
  a board in hand can read it, and with it decrypt every bundle. Encryption
  protects bundles on the server and in transit, not against an attacker
  with physical access. A later option is SWUpdate's per-device asymmetric
  encryption of `sw-description` (`CONFIG_ASYM_ENCRYPTED_SW_DESCRIPTION`).
- The keys from `hockey-ota-keys.sh` are development keys: private keys in
  plain files on the build machine. Production keys belong in an HSM or a
  protected signing host.
- The signature does not stop a downgrade: an older bundle you signed still
  installs. SWUpdate can refuse older versions (`-R`/`-N`); that is not set
  up here.
- The device trusts the CA and the AES key that are in the image it runs.
- The device does not check the dates of the certificates that sign bundles
  (`CONFIG_CMS_IGNORE_EXPIRED_CERTIFICATE`). Until NTP has set its clock, the
  board can be at 2018-03-09 ([The clock](#the-clock)), earlier than any
  certificate's `notBefore`, and a local install would then fail with
  "certificate is not yet valid". The chain and the signature are still
  checked. An expired signing certificate therefore still verifies: retire a
  key by rotating the CA. The hawkBit server's certificate is different: its
  dates are checked.

Rotating keys:

- **New signing certificate, same CA**: replace `signing.*.pem`; devices need
  nothing new, since they trust the CA.
- **New CA or new AES key**: first ship an update, signed and encrypted with
  the **old** keys, whose image contains the **new** CA certificate or AES key
  (rebuild `hockey-ota-image` with the new `ca.cert.pem` / `aes-device.key`
  but the bundle with the old `signing.*` / `aes-build.key`). Once every
  board runs it, sign and encrypt with the new keys only. A board that missed
  that update can only be reflashed. There is no build support for mixing the
  two sets of keys yet: point the variables at the right files by hand in
  `local.conf`.

## 10. Troubleshooting

Logs: SWUpdate, `hockey-boot-ok`, `hockey-ntp` and `hockey-grow-data` log to syslog
(`/var/log/messages`, or `logread` with busybox syslog). `hockey-boot-ok` also
writes to the console. U-Boot's `hockey-ota:` lines are on the serial
console.

| Symptom | Cause and fix |
|---|---|
| `Signature verification failed`, or `ERROR : Compatible SW not found` with a CMS error | The bundle was signed with a key the device's CA did not issue. Check `HOCKEY_KEYS_DIR`, and that the image and the bundle were built with the same keys. |
| `Signature verification failed` although the keys match | The device's SWUpdate checks certificate dates (built without `CONFIG_CMS_IGNORE_EXPIRED_CERTIFICATE`) and its clock is before the certificates' `notBefore`. Check `date` on the board and `openssl x509 -noout -dates -in signing.cert.pem`. |
| Decryption error, or `sw-description` cannot be parsed | Different AES keys in the image and the bundle. Compare `/etc/swupdate/aes.key` on the device with `aes-device.key`. |
| `HW compatibility not found` | The bundle is not for `beaglebone-black` / `1.0`. The board and revision come from `-H` in `09-hockey-swupdate-args` (there is no `/etc/hwrevision`). |
| `No software set/mode` or `stable,unknown-slot` | The kernel command line has no `hockey.slot=`: the board did not boot through the OTA `boot.scr`. Check that the boot partition has the `boot.scr` from this build. |
| `fw_printenv` fails or shows `Cannot read environment` | `/etc/fw_env.config` does not match the U-Boot build, or `mmcblk1boot1` is missing. Check that `CONFIG_ENV_*` in `hockey-ota.cfg` and `fw_env.config` agree. |
| The board always boots the same slot after an update | SWUpdate did not reach `bootenv` (the install failed; check syslog), or `boot.scr` rolled back. `fw_printenv ustate`: `3` means rolled back (`0` once reported to hawkBit, `4` after a local install). |
| Rolls back although the new slot looks fine | The health check failed (`hockey-boot-ok:` in syslog or on the console), or something hung before S65 and the watchdog fired. Watch the console during the boots after an update. |
| Boot loop with no rollback | `upgrade_available` is not `1`, so U-Boot does not count boots. Stop U-Boot and run `setenv hockey_slot a; saveenv; boot` (or `b`). |
| A bootloader update was skipped | It was the same as what is on the boot partition (`install-if-different`). Compare `/run/sw-versions` with `sha256sum` of the deployed files. |
| The clock is wrong | `/etc/init.d/hockey-ntp status`, and `hockey-ntp:` in syslog. The board needs DNS and UDP port 123 to a server in `/etc/default/hockey-ntp`. |
| SWUpdate logs a certificate error, and the board does not poll | First check `date` on the board (see "The clock is wrong"). Then check the server from the board: `openssl s_client -connect 10.0.0.1:443 -CAfile /etc/swupdate/hawkbit-ca.pem -verify_ip 10.0.0.1 </dev/null` must end with `Verify return code: 0 (ok)`. If not, the image has another CA, or the server's certificate has expired or is for another address. |
| The board does not poll, and SWUpdate logs a problem with the local certificate | There is no `/data/hockey/tls/device.pem`, for example after a reflash: enroll the board. |
| The board does not poll, and SWUpdate logs HTTP 400, 401 or 403 | 400: the certificate is not from this server's device CA. 401: it is for another controller ID. 403: it was revoked. Enroll the board again. |
| hawkBit shows the action still running after the reboot | SWUpdate reports at its next start from `ustate`. Check that it runs in suricatta mode (`ps`), the URL and certificates in `/etc/swupdate.cfg`, and syslog for HTTP errors. |
| Board does not boot at all after `hockey-update-full` | Bootloader broken: reflash with bbb-flasher ([section 8](#8-the-u-boot-update-option)). |

Reading and changing the environment:

```sh
fw_printenv                           # everything
fw_printenv -n hockey_slot            # one value
fw_setenv hockey_slot b               # boot slot B next time (both slots must be good)
fw_setenv upgrade_available 0 bootcount 0
```

At the U-Boot prompt: `printenv`, `setenv`, `saveenv`, `run bootcmd`.

## 11. Where things are

All under `meta-hockey-ota/` unless noted.

| Path | What |
|---|---|
| `hockey-poky.conf.json` (repo root) | The `bbb-ota` configuration, meta-oe and meta-swupdate sources. |
| `conf/fragments/bbb-swupdate.conf` | The `hockey-ota` override and all OTA variables with their defaults. |
| `conf/layer.conf` | The layer; depends on meta-swupdate and meta-oe. |
| `scripts/hockey-ota-keys.sh` | Creates the keys. |
| `recipes-core/images/` | `hockey-ota-image.bb`, `beaglebone-yocto-ab.wks`, `files/hockey-ota-image.post-install.sh`. |
| `recipes-core/bundles/` | `hockey-update.inc`, the two bundle recipes, their `sw-description` files, `update-counter.lua`. |
| `recipes-core/hockey-ota-base/` | `hockey-boot-ok`, `hockey-grow-data`, `hockey-ntp` (and its `ntpd` hook), SWUpdate's arguments and `swupdate.cfg`. |
| `recipes-core/hockey-ota-keys/` | Installs the CA certificate and AES key. |
| `recipes-core/packagegroups/` | `packagegroup-hockey-ota`: what the image adds. |
| `recipes-bsp/u-boot/` | U-Boot config fragment (env in boot1, boot counting), `boot.cmd`, `fw_env.config`. |
| `recipes-support/swupdate/` | SWUpdate `defconfig`, and patches to its hawkBit client. |
| `recipes-core/busybox/`, `base-files/`, `dropbear/` | busybox `watchdog` and `ntpd`; `/data` in fstab; SSH host key on `/data`. |
