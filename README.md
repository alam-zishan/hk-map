# HK Map Atlas 0.8.0

**[Download the tested ZIP](https://raw.githubusercontent.com/alam-zishan/hk-map/refs/heads/codex/eden-kit-0.8.0/HK-Map-Atlas.zip)** · [SHA-256](https://raw.githubusercontent.com/alam-zishan/hk-map/refs/heads/codex/eden-kit-0.8.0/HK-Map-Atlas.zip.sha256) · [Source and licenses](https://github.com/alam-zishan/hk-map/tree/489d402f73853d57f38e4e7ad29325f13a76bda0)

This build includes direct map transfers for long sessions and bench updates. The Mac, Windows or Linux computer runs the installer. The game and Atlas run together on Android.

Play Hollow Knight in Eden with a live map and Field Journal on a second Android display. The complete kit contains an Android app, an Eden add-on, two small Android programs and a setup script. **Use the whole kit.** Importing only the IPS files into Eden will not display the map.

## What you need

- An ARM64 Android device running Android 13 or later with an active secondary display. The tested device is an AYN Thor. The second display must accept Android app windows independently of the main display.
- Your own Hollow Knight for Switch, version 1.3.2.9, running in Android Eden. Setup checks the four loaded executable IDs. Other game versions, other game ports, desktop Eden and mirrored screens are unsupported.
- A Mac, Linux PC or Windows PC with Python 3.10+ and [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools). Extract Platform-Tools beside `setup.py` so the folder is named `platform-tools`, or put `adb` on PATH. No compiler, root or Python packages are needed.

## First run

1. Enable the second display. In Android Developer options, enable USB debugging, connect a data cable and accept the prompt for your computer.
2. In Eden, open Hollow Knight's per-game **Graphics → Advanced** settings. Set **GPU Mode** to **Accurate**. Launch the game once with those settings, then exit emulation through Eden. Leave the library open. This provides the compatibility log. Do not launch a different game before installation.
3. Extract the complete release ZIP. In the folder containing `setup.py`, open a terminal. Run `python3 setup.py` on macOS or Linux, or `py -3 setup.py` on Windows. To check compatibility first, add `check`. The script chooses the connected device, second screen, Eden package and single save directory when unambiguous.
4. On the second screen, enable **Enable bottom-screen map** and tap **Open on bottom screen**. Allow **Display over other apps** if Android asks. Ignore the optional demo image field.
5. In Eden, check that **HK Map Live** is enabled under Hollow Knight's add-ons. Launch the game and load your save. The first owned area pins automatically. Equip **Wayward Compass** for the Knight marker and routes. Other owned areas appear over the next few seconds.
6. Tap **World**, then a label to open its area guide. Tap terrain to zoom. Tap **Journal** to see the Knight and Progress. On the live map, tap a room for directions. L3 on a supported controller unpins. Reopen Atlas or hold L1 and press L3 to pin again.

## After reboot

Keep the extracted folder. Before launching Hollow Knight, run `python3 setup.py start` or `py -3 setup.py start`. This starts the Android helpers again. Open the map if prompted. You can disconnect the computer once both helpers and the map are running. Android may also stop helpers when USB debugging is disabled.

## If something is missing

- Run `python3 setup.py --help` for device, display, Eden package, save user and controller options. Use `--controller off` for touch only. When a controller is ambiguous, automatic input can remain disabled.
- With no existing save, play until the first save, then run `setup.py start` using the Python command above. Multiple Eden users need `--eden-user` for saved journal details. Use `--no-journal` to skip save access entirely. Live map operation is independent.
- A previous development APK may be signed differently. Back up any custom settings you need and remove only **HK Map Atlas** before installing the release. Do not uninstall Eden. Reinstalling Atlas resets its preferences, pins and in-memory trails.
- If a log is missing or IDs do not match, repeat step 2. Do not rename patches to fit another version. On a blank map, check map ownership, the active add-on, the second display and Eden's play button. If a bench update leaves the map waiting, check that both the relay and the game add-on include the direct image fix. Older builds may require saving and restarting Eden when its log fills.

## Data and removal

Setup uses ADB shell access to install the app, allow its overlay, place four patches under the selected game's **HK Map Live** directory and run the helpers. The relay reads local position packets, Eden logs and compatible controller buttons. The optional journal reads selected values from the active save, without writing to it. These programs run locally. The download includes no game, keys, saves, map captures or personal routes.

To remove, save and exit the game, disable **HK Map Live** in Eden and remove only that add-on, uninstall **HK Map Atlas**, then reboot to stop the helpers. See the [setup guide](https://github.com/alam-zishan/hk-map/blob/489d402f73853d57f38e4e7ad29325f13a76bda0/agent-setup.md) for the exact file list, troubleshooting and cleanup. Disable USB debugging when you no longer need it.

HK Map code is MIT licensed. The offline directed room table is derived from [RandomizerMod](https://github.com/homothetyhk/RandomizerMod/tree/cad3d5a7b73ed3ddf4af43795b20c23ced14bb4c) under LGPL-2.1. See `assets/LICENSE-RandomizerMod.txt` and `tools/prepare-passages.py`. Hollow Knight belongs to its rights holders. This is an independent fan project.
