# Set up HK Map Atlas over ADB

Use the [player quick start](docs/quick-start.md) for a normal install. These instructions cover verification, multiple devices, upgrades, development and removal. Use a private directory outside the repository for backups. Keep saves, screen captures, signing keys, logs and route records out of Git.

## Requirements

| Component | What to check |
| --- | --- |
| Android | Android 13 or later, ARM64, two independent displays, touch input for the map, USB debugging and permission for overlays. A gamepad is optional. |
| Eden | An Android build with ExeFS add-ons, readable application files and the expected log format. Tested on Eden `1f6734c` on an AYN Thor running Android 13. |
| Hollow Knight | Your own Switch game `1.3.2.9` with title ID `0100633007D48000`. Own a map to see it. Equip Wayward Compass for position and routing. |
| Installer | Python 3.10+ and [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) on the host computer. No root, compiler, pip dependencies or separate data downloads. |
| Release | [HK-Map-Atlas.zip](https://github.com/alam-zishan/hk-map/releases/latest/download/HK-Map-Atlas.zip) and its [checksum](https://github.com/alam-zishan/hk-map/releases/latest/download/HK-Map-Atlas.zip.sha256). Use the packaged kit for installation. GitHub’s source archives contain source code only. |

The installer supports Windows, macOS and Linux paths. Physical testing used macOS and a Thor. Other hosts and compatible handhelds still need hardware testing. Desktop Eden, mirrored displays and other game builds are outside this release.

## 1. Check the device and game

1. Turn on both displays. Enable USB debugging, connect a data cable and accept the Android authorization prompt for this computer. Check `adb devices -l` if the device is missing.
2. In Eden, long-press Hollow Knight. Check the title and version under **Info**. Set its per-game **Graphics → Advanced → GPU Mode** to **Accurate**. Balanced can misalign captured labels. Eden records Accurate as `Renderer.gpu_accuracy: High`.
3. Run the game once. Save safely and exit emulation to Eden’s library. Leave Hollow Knight as the most recent game. Changing patches while the game is active requires a clean exit. Preserve unsaved progress.
4. Compare the ZIP hash with the checksum file. Use `shasum -a 256 HK-Map-Atlas.zip` on macOS, `sha256sum HK-Map-Atlas.zip` on Linux or `Get-FileHash .\HK-Map-Atlas.zip -Algorithm SHA256` in PowerShell.
5. Extract the whole ZIP. Put `platform-tools` beside `setup.py` or add ADB to PATH. Open a terminal in `HK-Map-Atlas`. For Windows replace `python3` with `py -3` throughout.

```sh
python3 setup.py check
```

This optional check verifies the local runtime files, device, display, latest game launch, installed add-on layout and available save folders. It does not install anything. A missing save is allowed. If Eden’s latest log is stale, repeat step 3. The [installer](tools/setup.py#L135) requires all four IDs below because offsets depend on the exact executables. Keep these checks in place even when the version label looks right.

| Module | Build ID and IPS filename stem |
| --- | --- |
| main | `155C8506C654FB4DB14CC3AA668D029E` |
| rtld | `0923E361F72CAD629BD0149FC54D62255DF7A871` |
| subsdk0 | `80D47EC27D36E0FE5B5643C07D7065131F1215DF` |
| sdk | `8BB65519BC6399AB432E0BA7CDB16E2B0C16A6D8` |

## 2. Install and play

```sh
python3 setup.py
```

Setup chooses one connected device, one active secondary display, one Eden package and one save directory when possible. It checks the signed APK and transferred files, installs the four patches, starts the Android shell helpers, requests overlay access and opens Atlas. A compatible existing install is reused. If setup stops partway, correct the reported problem and rerun it with the same options.

1. Enable **Enable bottom-screen map** and tap **Open on bottom screen** in Atlas. Grant **Display over other apps** manually if prompted. Leave the demo image empty.
2. In Eden’s Hollow Knight add-ons, enable **HK Map Live**. Start the game and load the intended slot. Resume Eden if it shows the play button. The map pins when the first owned area is available.
3. Check the area, marker and journal. After the helpers start, the cable can be disconnected. Some Android systems stop shell processes when debugging is disabled.

### Device selection

Use `python3 setup.py --help`. Repeat applicable flags on later runs. The following are placeholders. Use the values reported by the device.

| Option | Use |
| --- | --- |
| `--adb PATH` | Choose an ADB executable. Quote paths containing spaces. |
| `--serial SERIAL` | Select one result from `adb devices -l`. The installer also accepts `ANDROID_SERIAL`. |
| `--display ID` | Select an enabled non-primary screen from `adb shell cmd display get-displays`. Automatic selection ignores virtual displays. To change screens, turn off the Atlas map first. If a display disconnects, reconnect it and open Atlas again. |
| `--eden-package PACKAGE` | Choose the installed Eden package reported by `adb shell pm list packages`. Setup derives all Eden paths from it. |
| `--controller auto` | Prefer the built-in Odin Controller or detect one compatible gamepad by its Linux buttons. Use `--controller eventN` with the actual event number from `adb shell getevent -lp`, or `--controller off` for touch only. |
| `--eden-user HEX` | Select the user directory printed by setup when multiple users have saves. This selects the user, not a slot. |
| `--no-journal` | Skip save access. The map and live Knight readings work without the reader. |

When running ADB diagnostics with multiple devices, add `-s SERIAL` immediately after `adb`.

### Start the Field Journal

The normal installer starts the optional reader when one save directory matches. After a new game creates its first save, or after a reboot, run the following from the extracted kit before starting Hollow Knight.

```sh
python3 setup.py start
```

This checks the installed components and resumes missing helpers. Use the default install action if the APK, patches or helper binaries changed. The active slot comes from game telemetry. The reader selects `user1.dat` through `user4.dat` under the selected user’s title directory and accepts only the installed Atlas UID. It returns selected values on request and never writes a save. Saved progress, equipment and encounters can lag behind play. Health, Lifeblood, Soul and Geo come from the live game.

## Check the atlas

The commands below assume a single device and a POSIX shell. Read only the small diagnostic excerpts you need.

```sh
adb shell pidof dev.hkmap.atlas
adb shell pidof hk-map-relay
adb shell pidof hk-map-journal
adb shell tail -n 30 /data/local/tmp/hk-map-relay.log
adb shell tail -n 10 /data/local/tmp/hk-map-journal.log
```

- Look for `Connected to HK Map`, an area registration and `Received` lines. `Reading controller at` is optional. The journal PID may be absent when save reading was skipped.
- Compare the displayed area with the game. Let the other owned areas finish. Use [capture verification](FEATURES.md#how-to-verify-capture) to compare the latest relay session with the exact active save. Check labels visually too. A count alone cannot establish that each image is correct.
- Open World, select an area name, return, then tap terrain. Check the Knight’s meters against the game. Compare Progress with the last save. Open a destination and cancel it. A blue estimate should work even with no recorded crossings when a reference path exists.
- With the player’s permission to move, walk across a doorway and back. The guide should stay visible through the transition, shorten on approach and extend on backtracking. Check L3 unpin and L1 + L3 pin on supported controllers. Record which tests used real input and which used replay.

### Troubleshooting

| Symptom | Action |
| --- | --- |
| Missing log, wrong game or module mismatch | Confirm the selected package, version and latest launch. Check all four IDs. Never rename a patch to force a match. |
| Android rejects an update | Compare signer and version. A debug build may have another signer. Back up required settings before removing only `dev.hkmap.atlas`. Reinstall the release and enable the map again. Leave Eden and other packages installed. |
| Unexpected add-on files | Inspect and back up the whole **HK Map Live** folder. Move the conflicting copy outside the title’s load directory before retrying. Setup refuses to overwrite an unfamiliar layout. |
| Waiting for image or stale labels | Verify Accurate mode, four active patches, relay log path, map ownership and game play state. Start the helpers before launching the game. At 100 MiB Eden can stop writing map images. Check for `via=udp` in the relay’s `Received` lines. The direct copy needs both the main patch and the matching relay. On older builds, save, exit and reopen Eden for a fresh log. |
| Journal missing | Check the reader PID, selected Eden user and current slot. A reader belonging to another app UID requires a fresh helper session. Reboot after saving, then run setup again. |
| No marker, line or gamepad | Check Wayward Compass and current-room visibility. Directions stay within a mapped area. An absent connection does not prove a destination is unreachable. Touch works without a gamepad. |

For an advanced relay restart during the same verified game session, the relay supports `HK_MAP_RESUME_IMAGES=1` alongside `HK_MAP_EDEN_IMAGE_LOG`. Use it only with the current log containing the original captures. It waits for a matching live sample and checks profile, generation, revision and root. Ordinary startup skips old images. [Protocol details](docs/architecture.md#3-carry-positions-and-images-to-android)

## Removal and rollback

Save and exit Hollow Knight first. Disable **HK Map Live** in Eden. Turn off the Atlas map and reboot Android to stop both helpers. Back up the exact old components before replacing them. Verify package, device and folder contents before deleting anything.

- Uninstall **HK Map Atlas** (`dev.hkmap.atlas`) to remove its app data and overlay permission. This resets preferences. Leave the legacy `dev.hkmap.companion` package alone unless separately requested.
- Remove only `HK Map Live/exefs/<Build ID>.ips` for the four IDs above under `/sdcard/Android/data/<Eden package>/files/load/0100633007D48000/`. Remove empty Atlas directories. Never remove the parent load folder, Eden or its `nand` directory.
- Remove the two helper files `/data/local/tmp/hk-map-relay` and `/data/local/tmp/hk-map-journal` and their same-name `.log` files if no longer needed. Review any install backups separately. On upgrades, setup reports paths named `hk-map-backup-<token>` under Eden’s files directory and `.backup-<token>` beside replaced helpers.
- For rollback, restore a matching previous APK, patches and helpers together and recheck the add-on state. Android may require uninstalling Atlas before downgrading. Disable USB debugging when no longer needed.

## Build from source

Use a clean linked worktree following [AGENTS.md](AGENTS.md). The developer scripts use a POSIX shell. Put JDK 17, `zip`, Python 3.10+, Go 1.21+ and a matching LLVM suite on PATH. The verified tools included LLVM 20.1.8 and Go 1.27.5. Install Android SDK platform 35 and build tools 35.0.0. Set `ANDROID_SDK_ROOT` or `ANDROID_HOME`. Optional overrides are `HK_MAP_PLATFORM_JAR` and `HK_MAP_BUILD_TOOLS`.

```sh
sh build.sh
python3 -B -W error -m unittest discover -s tests -p 'test_*.py'
go test tools/live/relay.go tools/live/relay_test.go
go test tools/journal/read.go tools/journal/read_test.go
python3 tools/live/build-patch.py --capture-compass
```

The debug build runs all Java tests and creates `build/hk-map-debug.apk`. The patch builder finds `llvm-objcopy`, `llvm-readelf` and `clang`, including versioned LLVM 20 commands. Use `--objcopy` and `--clang` for explicit paths. The release builder also cross-compiles both static ARM64 helpers and packages the player kit.

For a release, supply your own signing keystore outside Git. Set `HK_MAP_KEYSTORE`, `HK_MAP_KEY_ALIAS` and `HK_MAP_STORE_PASSWORD` through a private environment. Set `HK_MAP_KEY_PASSWORD` if the key has a distinct password. Keep the same signing identity for updates. Never commit the key or credentials.

```sh
sh tools/release.sh
cd build
unzip -t HK-Map-Atlas.zip
```

Publish only `HK-Map-Atlas.zip` and `HK-Map-Atlas.zip.sha256` from the build directory. Extract a fresh copy in a different directory and repeat the player install and checks. Verify that the save is unchanged across installation, that the setup works without local route imports, and that the public download matches the tested bytes. Record version, checks and limits in [FEATURES.md](FEATURES.md).
