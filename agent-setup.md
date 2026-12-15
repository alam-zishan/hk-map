# Set up HK Map over ADB

Use this guide to install the native area map shown in the [README](README.md).
The setup puts the companion app, a relay, and four Hollow Knight add-on files on the Thor.
Eden continues to run the game on the upper screen.
Read the [architecture guide](docs/architecture.md) for the data flow and tool versions.

## 1. Check the device and game

Use the owner's AYN Thor with its lower display on, USB debugging enabled, and the ADB prompt accepted.
Use one host shell for the commands below.
Set `SERIAL` to the value for this Thor in the device list.
Use that value for every device command, including when several devices are connected.

```sh
adb devices -l
SERIAL=YOUR_SERIAL
EDEN_PACKAGE=dev.eden.eden_emulator
EDEN_FILES="/sdcard/Android/data/$EDEN_PACKAGE/files"
PROGRAM_ID=0100633007D48000
ADDON="$EDEN_FILES/load/$PROGRAM_ID/HK Map Live"
adb -s "$SERIAL" shell getprop ro.product.model
adb -s "$SERIAL" shell getprop ro.build.version.release
adb -s "$SERIAL" shell dumpsys package "$EDEN_PACKAGE" | grep -E 'versionName=|versionCode='
```

Verify the AYN Thor model and Android 13 or later.
The tested Eden build is `1f6734c` under package `dev.eden.eden_emulator`.
Verify the Eden build in its UI or startup log if the package output does not show its revision.
Long-press Hollow Knight in the Eden library and open **Info** to check the title and Program ID.
The supported game release is Hollow Knight for Switch `1.3.2.9` with Program ID `0100633007D48000`.

In Hollow Knight's per-game settings, open **Graphics** and scroll to **Advanced**.
Set **GPU Mode** to **Accurate**.
Launch Hollow Knight again to apply the setting.
On the tested Eden build, **Balanced** can shift captured pixels across image edges, which separates labels from their rooms.
Keep this setting local to Hollow Knight.

Check the most recent GPU accuracy entry after launching Hollow Knight.
Eden logs **Accurate** as `High`.

```sh
adb -s "$SERIAL" shell cat "$EDEN_FILES/log/eden_log.txt" |
  grep -F 'Renderer.gpu_accuracy:' | tail -n 1 | grep -F 'Renderer.gpu_accuracy: High'
```

Use the log from a normal launch of this copy of Hollow Knight to check which executables Eden loaded.
If you need a fresh log, launch the game and exit through Eden before installing the add-on.

```sh
adb -s "$SERIAL" shell cat "$EDEN_FILES/log/eden_log.txt" |
  grep -Ei '0100633007D48000|155C8506C654FB4DB14CC3AA668D029E|8BB65519BC6399AB432E0BA7CDB16E2B0C16A6D8|80D47EC27D36E0FE5B5643C07D7065131F1215DF|0923E361F72CAD629BD0149FC54D62255DF7A871'
```

The four executable IDs identify the main game, SDK, render, and runtime loader modules.
Verify the IDs from this launch before copying the patches.
Stop the install if the title, build IDs, or tested Eden build cannot be confirmed.
Report which check failed.

## 2. Build the install files

Work from the repository root in a task worktree per [AGENTS.md](AGENTS.md).
Use the [workstation requirements](docs/architecture.md#requirements) to set up the Android SDK, JDK, LLVM, Python, and Go.
Set `ANDROID_SDK_ROOT` and put the JDK and LLVM tools on `PATH`.

```sh
sh build.sh &&
  python3 tools/live/build-patch.py --capture-compass &&
  CGO_ENABLED=0 GOOS=linux GOARCH=arm64 go build -trimpath -o build/hk-map-relay tools/live/relay.go
```

Check for `build/hk-map-debug.apk`, `build/hk-map-relay`, and the four `.ips` files in `build/capture-compass/HK Map Live/exefs/`.
Keep the local signing key so future APK builds can update this app in place.
If the Thor has a copy signed with another key, report the APK install error and keep its existing app and settings.

### Separate install for an existing signing key

When the installed HK Map uses a different signing key, keep it and build Atlas side by side with `HK_MAP_PACKAGE=dev.hkmap.atlas sh build.sh`.
Use this same package override for future updates to that install.
Open it with `adb -s "$SERIAL" shell am start -n dev.hkmap.atlas/dev.hkmap.companion.SetupActivity`.
Run one map service at a time because both use port 42681.

## 3. Back up and install

Close Hollow Knight through Eden.
On an upgrade, copy any existing HK Map add-on and relay from the device to a local backup outside the repository before you overwrite them.
Use `adb -s "$SERIAL" pull "$ADDON" "$BACKUP/"` for the add-on and the same `adb pull` form for `/data/local/tmp/hk-map-relay`, with `BACKUP` set to your local backup folder.
Check for earlier HK Map variants in the game's Eden add-ons and disable them.
If `adb -s "$SERIAL" shell pidof hk-map-relay` reports a PID, stop that process with `adb -s "$SERIAL" shell kill PID` using the PID you found.
Keep the owner's game, saves, and other add-ons in place.

```sh
adb -s "$SERIAL" install -r build/hk-map-debug.apk &&
  adb -s "$SERIAL" push build/hk-map-relay /data/local/tmp/hk-map-relay &&
  adb -s "$SERIAL" shell chmod 755 /data/local/tmp/hk-map-relay &&
  adb -s "$SERIAL" shell "mkdir -p '$ADDON/exefs'" &&
  adb -s "$SERIAL" push 'build/capture-compass/HK Map Live/exefs/'*.ips "$ADDON/exefs/" &&
  adb -s "$SERIAL" shell ls -l "'$ADDON/exefs'"
```

Verify there are four matching IPS files and enable **HK Map Live** in Eden's add-ons for Hollow Knight.
If this folder has extra files from an earlier install, compare them to the backup before making further changes.

## 4. Start HK Map and play

```sh
adb -s "$SERIAL" shell am start -n dev.hkmap.companion/.SetupActivity
```

Open **HK Map Atlas**. Turn on **Enable bottom-screen map** and select **Open on bottom screen**.
If Android asks for **Display over other apps**, allow it for HK Map and select **Open on bottom screen** again.
Use the device or an authorized scrcpy session for these screens.
If only the owner can accept a prompt, tell them which prompt is shown and resume when it is accepted.

Start the relay before launching the game so it can read new map records from Eden.

```sh
if ! adb -s "$SERIAL" shell pidof hk-map-relay; then
  adb -s "$SERIAL" shell "HK_MAP_EDEN_IMAGE_LOG='$EDEN_FILES/log/eden_log.txt' nohup /data/local/tmp/hk-map-relay </dev/null >/data/local/tmp/hk-map-relay.log 2>&1 &"
fi
adb -s "$SERIAL" shell pidof hk-map-relay
adb -s "$SERIAL" shell cat /data/local/tmp/hk-map-relay.log
```

Launch Hollow Knight in Eden and load the owner's chosen save.
For this test, use Ancient Basin or Royal Waterways with the area map owned and Wayward Compass equipped.
The first owned area pins automatically after **Open on bottom screen**. Resume Eden if it shows a play button.
If the Thor task panel covers the map, dismiss it. If the map is already pinned, L3 will unpin it.
To pin again, hold L1 and click L3, then release L1.
Verify that gameplay stays on the upper display and that the area map stays on the lower display.
When Forgotten Crossroads is available, check that the Greenpath label is on the left and that both Resting Grounds labels stay with their arrows.
Move on safe ground and check that the Knight marker follows the player.
Click L3 again and check that the lower display returns to what was there before.
Restart the relay after a Thor reboot.

### Start the Field Journal

Atlas 0.7.1 uses the four IPS files from 0.7.0. Its relay reuses encoded packets and supports optional image recovery. The 0.7.0 relay is also compatible. For an APK-only upgrade, run `adb -s "$SERIAL" install -r build/hk-map-debug.apk` and open the lower map again. This resets routes and trails in the app. The running relay retains its maps. Stop the previous relay before replacing it and close the game before updating the add-on. The game loads the patch at launch. Once an owned area is pinned, open **Journal** and select **Knight**. Check for **Live** and compare masks, Geo and Soul with the upper display. **Last save** means no live counters reached the app. Check the patch and relay versions. **Paused** means the pinned feed has stalled.

The optional reader supplies the Nail, Progress and other saved details. It can start while the game is running. Use the same package name as the installed map. For the side-by-side Atlas build, run the following command from the task checkout after installation and again after each reboot.

```sh
SERIAL="$SERIAL" HK_MAP_PACKAGE=dev.hkmap.atlas sh tools/start-journal.sh
```

For the default build set `HK_MAP_PACKAGE=dev.hkmap.companion`. If several Eden user directories contain this game, set `EDEN_USER` to the exact user directory name. The reader checks the save’s profile against the live slot and requires version `1.3.2.9`. It only reads `user1.dat` through `user4.dat` inside that directory. The reader refuses to replace an existing process. To change users or update the helper, check `adb -s "$SERIAL" shell pidof hk-map-journal`, stop that helper by its PID, then run the command again.

Check that the slot and save time match the player. Verify Nail tier and base damage against the save. Use the top-left button to hide and restore the sidebar. In **Progress**, check Journey, grubs, Dreamer seals and Hunter’s Journal. Tap a charm to inspect it, then check that **Bosses** and **NPCs** keep their confirmed counts when you toggle **Hints**. Tap **Map** to return. A fresh save should appear within about five seconds while the journal is open. The map works independently if the reader stops.

### Check the atlas

For a relay restart while the same game and save are still running, 0.7.1 supports `HK_MAP_RESUME_IMAGES=1` alongside `HK_MAP_EDEN_IMAGE_LOG` in the relay launch command. Use this option only with a verified current Eden log from the same session containing the original area captures. The relay waits for a live direct sample from an owned area, reads that file once from the beginning, then continues following new records. Only matching profile, generation, revision and current root records can supply an image. It does not replay old positions or button presses. Confirm the area count and layout after reconnecting. Omit the option for a normal launch, a switched save or an old log. The default skips existing records.

[Measure both screens](docs/performance.md) with the game running. The profiler uses read-only ADB commands.


Use [the capture checklist](FEATURES.md#how-to-verify-capture) with the log path used at launch.
The default command above writes `hk-map-relay.log`. The 0.7.0 Thor check used `hk-map-atlas7.log`. The 0.6.0 check used `hk-map-knight.log`. Earlier Atlas checks used `hk-map-atlas.log`.
If the game still sends positions but Eden’s log has stopped growing at 100 MiB, the relay can miss images. After saving through the game menu with the owner's approval, exit emulation and fully close and reopen Eden. Verify a new `eden_log.txt`, restart the relay and reload the slot. Switching titles in the same Eden process did not clear the limit on the test Thor.

Tap the map icon for World. Tap a name to view its area guide, then **Map** to return. Check terrain zoom and the return arrow.
Verify the gold guide by tapping a known connected room. Check a blue estimate for an unrecorded path. If a Shade is active in the area, tap the Shade icon.

To reuse local observations from a matching save, optionally run these commands before starting the relay.

```sh
go run tools/live/relay.go --learn < build/eden.log > build/walks.bin
adb -s "$SERIAL" push build/walks.bin /data/local/tmp/walks.bin
```

Add `HK_MAP_WALKS=/data/local/tmp/walks.bin` before `nohup` in the relay start command for that save.
The binary stores directed room pairs for a specific save slot. Discard it when that slot is reused.

## 5. Report or roll back

Report the game and Eden build, the three installed components, and which checks passed on each screen.
If you cannot run a live check, state which check remains.
For a blank map, check the relay log for `Reading Odin Controller`, `Connected to HK Map`, and `Received … map revision`.
Use the [diagnostic table](docs/architecture.md#verify-and-diagnose) for the next check.

To stop using HK Map, close the game, disable **HK Map Live** in Eden, turn off **Enable bottom-screen map**, and stop the relay and optional journal reader by their PIDs.
Restore the previous add-on and relay from your backup if you need to roll back an upgrade.
Verify that Hollow Knight starts normally with the owner's previous add-on state.
