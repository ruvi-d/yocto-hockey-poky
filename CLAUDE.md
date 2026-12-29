# CLAUDE.md

Yocto (wrynose) dev environment set up with bitbake-setup. See `README.md` for
the repo layout and human setup steps.

## Where to make changes

- Local customizations go in `meta-hockey/` (tracked); OTA (SWUpdate) ones go
  in `meta-hockey-ota/`.
- `bitbake-builds/` is generated and untracked. Do not edit the upstream layers
  under `bitbake-builds/*/layers/`; use a bbappend in `meta-hockey` instead
  (`meta-hockey-ota` for OTA changes).
- Sources, layers and machines are defined in `hockey-poky.conf.json`.

## Running bitbake commands

Each Bash tool call is a fresh shell, so source the build environment and run
the command in the **same** call, under `bash` (the default shell is zsh):

```sh
bash -c '. /workspace/yocto-hockey-poky/bitbake-builds/<build>/build/init-build-env >/dev/null && bitbake-getvar --value MACHINE'
```

- Pick `<build>` from `ls bitbake-builds/` (e.g. `hockey-qemuarm64`,
  `hockey-qemuarm`, `hockey-bbb`). If exactly one exists, use it. If more than
  one exists and the user hasn't said which, ask. If none exists, ask before
  running `./setup.sh <config>`.
- `init-build-env` changes into the build directory, so paths after it are
  relative to `bitbake-builds/<build>/build`.
- `DL_DIR` and `SSTATE_DIR` come from the container environment (shared
  caches in `/workspace/caches`). Do not set them in `local.conf`.

Useful commands (all after sourcing as above):

| Purpose                          | Command                                        |
|----------------------------------|------------------------------------------------|
| Check a variable                 | `bitbake-getvar --value VAR [-r recipe]`       |
| Parse only (fast sanity check)   | `bitbake -p`                                   |
| Build a recipe or image          | `bitbake <recipe>`                             |
| Run one task                     | `bitbake -c <task> <recipe>`                   |
| Find which layer provides recipe | `bitbake-layers show-recipes <recipe>`         |

## Long builds and failures

- Image and toolchain builds can take far longer than the tool timeout. Run
  them in the background and add `-q` to keep output short.
- On failure, read the task log named in the error, under
  `tmp/work/<arch>/<recipe>/<version>/temp/log.do_<task>`.
- Only one bitbake server can use a build directory at a time. The VS Code
  BitBake extension may already be running one; if bitbake reports a lock,
  wait or ask the user. Do not kill bitbake processes.
- Do not run `bitbake -c cleanall`, delete `tmp/`, or touch the shared caches
  without asking: the caches are shared by all builds.

## Linting (oelint-adv)

Run `oelint-adv <files>` from the repo root so it reads `.oelint.cfg`. Fix
warnings where you can. When a warning is a false positive, or the code must
stay as it is:

- Suppress one line by putting this comment directly above it, preceded by a
  comment that says why:
  `# nooelint: <rule.id>[,<rule.id>]` (e.g. `oelint.vars.layerconf`).
- For `oelint.vars.mispell.unknown` on a project variable (e.g. `HOCKEY_*`),
  add the name to `variables/known` in `.oelint-constants.json` instead.
- Suppress a rule everywhere only with `suppress` in `.oelint.cfg`, and only
  when the user agrees.

## runqemu

`runqemu slirp nographic` takes over the terminal and waits for a login, so do
not run it from the Bash tool. Ask the user to run it in a BitBake terminal.

## BeagleBone Black

The `bbb` config (`MACHINE = "beaglebone-yocto"`) targets real hardware. Its
images are in `tmp/deploy/images/beaglebone-yocto/`. For SD cards and eMMC
flashing with bbb-flasher, see "BeagleBone Black" in `README.md`. In short:
`bitbake bbb-recovery` builds the `bbb-recovery/` folder, separately from any
image. The flasher has its own kernel (`linux-yocto-flasher`); flasher-only
kernel config goes in its `flasher.cfg`, not in a `linux-yocto` bbappend.

`bbb-ota` is the OTA config (see `README-OTA.md`). Its recipes and bbappends are
in the `meta-hockey-ota` layer, which only `bbb-ota` adds, and the bbappends act
only under the `hockey-ota` override (the `meta-hockey-ota/bbb-swupdate`
fragment).
