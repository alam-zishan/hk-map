# HK Map

See [current features and device checks](FEATURES.md) for the live 0.7.1 build. See [Thor measurements](docs/performance.md) for CPU, GPU and RAM use.

HK Map pins Hollow Knight's own area map on the AYN Thor's lower screen while the game runs in stock Eden on the upper screen.
The native map add-on reads the game's Quick Map rules and shows the Knight's live position.
The live map adds fading movement dots, room directions and a zoomable view of all owned areas.
Tap **Journal** on a pinned map for live Knight health, Lifeblood, Soul, reserve and Geo. The [read-only save helper](agent-setup.md#start-the-field-journal) adds the Nail and base damage, Progress, abilities, inventory, charms, bosses, NPCs and area notes.
Update the add-on, relay and APK together for live stats.

| Upper display | Lower display |
| --- | --- |
| ![Hollow Knight gameplay in Royal Waterways](docs/images/hk-map-upper.png) | ![HK Map pinned in Royal Waterways with the Knight marker near Ancient Basin](docs/images/hk-map-lower.png) |

The screenshots show the Royal Waterways test on an AYN Thor.
Give [the ADB setup guide](agent-setup.md) to your agent to install the two-screen map.
Set Eden's per-game **GPU Mode** to **Accurate** for Hollow Knight to capture intact area maps.

Read the [product design](docs/product-design.md) for the player experience and design decisions.
Read the [architecture and run guide](docs/architecture.md) for the data flow, compatibility, and complete native-map setup.
See the [work explanation](work-explanation.md) for the implementation history and test results.

HK Map source code and documentation are available under the [MIT License](LICENSE).
Hollow Knight game imagery belongs to its rights holders.

## Controls

| Input | Result |
| --- | --- |
| Hold L1 | Preview the map. |
| Click L3 while holding L1 | Pin the map. |
| Release L1 after pinning | Keep the map open and keep playing. |
| **Open on bottom screen** | Pin the first owned area automatically. Resume Eden if paused. |
| **Journal** | **Knight** shows the meters and equipped Nail. **Progress** shows Journey, grubs, Dreamers and Hunter’s Journal. Tap a list row to enlarge the illustration and read the notes. |
| Top-left menu button | Hide or restore the journal sidebar. Atlas remembers your choice. |
| **Map** at top right | Return to the map and current route. |
| **Bosses** or **NPCs** → **Hints** | Show unconfirmed names and hints. The toggle resets when you leave the page. |
| **World** and **Return** | Explore all charted areas or go back to the live area. Tap a name for the area guide, or tap terrain to zoom. |
| Tap a room in the live area | Gold uses recorded crossings. Blue marks an estimated path. |
| **Route to Shade** | Fit the route to the active Shade on screen. **Cancel** clears the route. |
| Tap **Follow** | Zoom to twice the overview scale and keep the Knight centered. |
| Drag with one finger | Move the pinned map. |
| Pinch with two fingers | Zoom in or out around your fingers. |
| Tap **Reset** | Return to the full area view from follow or manual zoom. |
| Click L3 | Restore the previous lower screen. |

The bottom map reads movement even when you release L1.
Hollow Knight keeps its normal L1 action on the upper screen.
HK Map 0.3.5 marks your position with a Knight head with a dark cyan outline.
The marker stays the same size as you zoom.
HK Map 0.3.7 fits the visible artwork and labels closer to the lower screen edges.
The header shows the area name, such as Ancient Basin.
A drag or pinch leaves Follow and gives you manual control.
Follow stays selected across rooms and area changes while the game runs.

A game restart clears the live room view's pin.
After your save loads, hold L1 and click L3 to pin the view again.
If it stays hidden, check that the HK Map service and the relay are running.

On November 28, 2026, the Thor test verified preview, pin after release, L3 unpin to Cocoon, and live marker movement in the Lower Tram.
Stock Eden remained in focus while the right and left movement tests ran.

## How it works

1. **Switch game patch.** Eden applies an IPS32 file only for Hollow Knight Program ID `0100633007D48000` and executable Build ID `155C8506C654FB4DB14CC3AA668D029E`.
   The native area add-on reads the Knight's Unity `Transform.position` and the current scene name every two game frames.
   It sends each area position as a UDP packet to `127.0.0.1:42682` through Unity's Switch socket service.
   It also writes an update every eight frames to Eden's log for the image transfer and fallback feed.
2. **Thor relay.** A small Go program runs on Android as the ADB shell user.
   It receives direct positions, follows `YuzuNative` messages in Android logcat, and reads L1 and L3 from the Thor's Odin Controller.
   Eden batches debug messages, so the direct position feed reaches the relay sooner. [Eden debug buffering](https://github.com/eden-emulator/mirror/blob/d99a8c65ccfdd7dcf9ff80a8aac0ff8109998c47/src/core/hle/kernel/svc/svc_debug_string.cpp#L16-L44)
   It sends the room, X and Y, button states and available Knight readings over TCP to `127.0.0.1:42681` on the same Thor.
3. **Android companion.** A Java `ServerSocket` receives the updates and checks the title and executable IDs in each frame.
   The app reads its Hollow Knight opt-in from Android `SharedPreferences`.
   Android `DisplayManager` selects the lower display, and `WindowManager` creates an overlay on that display.
   New positions trigger a redraw on the Android `Canvas`. Repeated positions keep the feed live without redrawing the map.
   The app removes its overlay when the map closes and leaves gamepad focus with the active app.
4. **Workstation tools.** ADB installs the app, patch, and relay and starts the relay.
   scrcpy mirrors the displays for inspection when you want to see them on the workstation.

The standard position patch logs the active room and its local coordinates every eight frames.
The native map add-on adds artwork, ownership, the mapped-room list revision, the projected Compass position and Knight readings.
The patch targets the Switch build above and the native CPU layout observed in stock Eden `1f6734c`.
Use the patch only with that combination.

At 60 game frames per second, one sample every two frames gives 30 position updates per second.
In the Thor movement test, the relay received 30 updates per second and the lower display presented 29.7 frames per second.

## Build

Use the [ADB setup guide](agent-setup.md) for the native map shown above.
The commands in this section build the room-view variant.

Use JDK 17, Android SDK platform 35 and build tools 35.0.0, Python 3, Clang, LLVM objcopy, and Go.
Set `ANDROID_SDK_ROOT` and put the JDK and LLVM tools on `PATH`.
Run from this directory.

```sh
sh build.sh
python3 tools/live/build-patch.py
CGO_ENABLED=0 GOOS=linux GOARCH=arm64 go build -trimpath -o build/hk-map-relay tools/live/relay.go
```

The APK contains the receiver and renderer.
The IPS32 file contains the game patch.
The Go binary is the relay.
The build uses a local development signing key outside the repository.

## Native area maps

The patch selects the area's map from the active scene and checks whether the save owns it.
Unity copies the game's map artwork and renders it with a private camera as you enter the area.
The normal game view stays on the upper screen.
Unity renders the regional map at 1920 × 1080 and encodes it as a PNG.
The Go relay follows Eden's disk log for the full PNG and follows Android logcat for live position and map state.
The Android app caches the image while the save, area, and mapped-room revision match.
The game patch records the camera framing from that same capture and uses it for later marker updates.
The Android app fits the visible area artwork and uses one coordinate transform for the artwork and the marker position.
The marker itself stays the same size.

On November 29, 2026, the Thor test of the 640 × 360 capture switched the pinned map from Ancient Basin to Royal Waterways on entry to `Abyss_02`.
The jump crossed with L1 released.
The projected marker matched the native compass at the Ancient Basin exit and continued to track movement.
The updated build showed the first Waterways image within 0.34 seconds of the first room sample, down from about five seconds.
Returning to Waterways showed the cached image within 0.16 seconds of the room sample.
At 1920 × 1080, the first Waterways image appeared within 1.07 seconds, and the cached image appeared within 0.15 seconds.

Hold L1, click L3, then release L1 to pin the lower map.
The first capture can show **Waiting for area map** while the game renders and sends the image.
Hollow Knight anchors the map marker at the tram entrance while the Knight walks inside the tram.
The lower map has one live marker and shows the native region without the upper-screen HUD.
Automatic capture uses the area and ownership rules from the game's Quick Map.
Pinning and unpinning control visibility.

Build the four-file add-on from this directory.

```sh
python3 tools/live/build-patch.py --capture-compass
```

With the game closed, copy all four IPS files from `build/capture-compass/HK Map Live/exefs/` into the title's `HK Map Live/exefs/` folder.
Install the APK and start the rebuilt relay before loading the save.
Start it with the image log path in its environment.

```sh
adb -s SERIAL shell 'HK_MAP_EDEN_IMAGE_LOG=/sdcard/Android/data/dev.eden.eden_emulator/files/log/eden_log.txt nohup /data/local/tmp/hk-map-relay </dev/null >/data/local/tmp/hk-map-relay.log 2>&1 &'
```

[Capture implementation and comparison results](work-explanation.md#automatic-area-maps)

## Regional map and directions

The companion and relay retain compressed maps for all 14 areas. The app keeps two recent full-size decoded images and builds cropped tiles on demand for World.
It reuses an image when the save session, area, and map revision match.
Full and cropped views share the image and use the same coordinate transform for the dots and touch.
The renderer draws no regional image for an unowned area and accepts routes only through rooms listed as visible.

The top row has book, map, compass and fit icons for Journal, World, Follow and Reset. Hold a control for its label. The lower row has a crosshair to select a destination, a Shade icon, crossed arrows for alternatives and X to cancel.

**Route here** selects the room under a tap and offers up to three paths through known, directed passages.
**Route to Shade** appears when an active Shade is visible and the feed supplies a current position.
**Previous life** shows the prior trail for the active image revision.
A line connects the Knight to the destination. The line shortens as you move forward and grows back when you retrace your steps. The arrow and text indicate the next direction.
The guide prefers recorded paths. Estimated routes use [directed room connections](features/route.md#companion-status). Turns are approximate and locks or missing abilities can block a suggested path.

## Regional demo

To try the generated regional map, start HK Map on the lower display.
Stop the live relay for the duration of the test so the receiver can accept the demo connection.

```sh
adb -s SERIAL forward tcp:42681 tcp:42681
python3 tools/demo-feed.py --regional
adb -s SERIAL forward --remove tcp:42681
```

The demo pins the map, simulates a death, reveals a room in a new revision, enters an unowned area, returns to the cached map, and unpins.
Start the live relay again when the demo ends.
The demo uses generated art and data.

## Switch map-state probe

Build the optional diagnostic patch with `python3 tools/live/build-patch.py --map-state-probe`.
It writes to `build/map-state-probe/` so it stays separate from the regular install artifact.
It logs save and map fields and the result of the game's own bench update for the documented Switch build.
It sends state through Eden's log.
The bottom screen still uses the live room view while the native image capture is in development.
Keep only one copy of the patch active for the game.
The Thor test verified the map-state record after restarting and a bench result of `0` when sitting added no rooms.
[Switch fields and render findings](work-explanation.md#switch-build-inspection)

The separate [capture development tests](work-explanation.md#capture-development-tests) document the private camera and PNG transport tests.
The standard build below uses the room view.

## Install and start

Use `adb devices -l` to find the Thor's serial and replace `SERIAL` below with that value.
Run the model check before installing or copying files.

```sh
adb devices -l
adb -s SERIAL shell getprop ro.product.model
adb -s SERIAL install -r build/hk-map-debug.apk
adb -s SERIAL push build/hk-map-relay /data/local/tmp/hk-map-relay
adb -s SERIAL shell chmod 755 /data/local/tmp/hk-map-relay
```

With Hollow Knight closed, copy the patch to the game's Eden add-on folder.

```sh
adb -s SERIAL shell 'mkdir -p "/sdcard/Android/data/dev.eden.eden_emulator/files/load/0100633007D48000/HK Map Live/exefs"'
adb -s SERIAL push 'build/HK Map Live/exefs/155C8506C654FB4DB14CC3AA668D029E.ips' '/sdcard/Android/data/dev.eden.eden_emulator/files/load/0100633007D48000/HK Map Live/exefs/'
```

In **HK Map**, turn on **Enable bottom-screen map**, then select **Open on bottom screen**.
If Android asks, grant HK Map **Display over other apps**, then select **Open on bottom screen** again.
The foreground service uses this permission to draw on the lower display without starting a second activity that takes controller focus.
Start one copy of the relay.
The relay runs under the Android shell, so start it again after the Thor reboots.

```sh
adb -s SERIAL shell 'nohup /data/local/tmp/hk-map-relay </dev/null >/data/local/tmp/hk-map-relay.log 2>&1 &'
adb -s SERIAL shell pidof hk-map-relay
```

Open Hollow Knight in Eden and load your save.
Hold L1 and click L3 to pin the room map.

## Verify and remove

The Eden entries in logcat report the room and float values from the game.
The relay log reports the controller it opened, the room it detected, and the app connection.

```sh
adb -s SERIAL logcat -b main -T 1 -v time -s YuzuNative:I | rg --line-buffered 'HKMAP-LIVE/1'
adb -s SERIAL shell cat /data/local/tmp/hk-map-relay.log
```

To mirror the Thor, use two terminals or two scrcpy windows.
Use the display IDs from your Thor.
This Thor reported 0 for its upper screen and 4 for its lower screen.

```sh
scrcpy -s SERIAL --list-displays
scrcpy -s SERIAL --display-id=0
scrcpy -s SERIAL --display-id=4 --no-audio
```

To remove the prototype, close Hollow Knight, disable **HK Map Live** in Eden's Hollow Knight add-ons, and turn off the app's enable switch.
Stop the relay by its PID from `pidof hk-map-relay`.
The patch and relay can also be deleted from the exact paths above.

<details>
<summary>Data format and earlier transport test</summary>

The payload in Eden's log is `HKMAP-LIVE/1 HEX_X HEX_Y ROOM`.
The 8-digit hex fields are the bit patterns of Unity's 32-bit floating-point coordinates.
The relay decodes those fields and sends one ASCII line per update with tabs between fields.

```text
HKMAP/2  program_id  build_id  area  room  world_x  world_y  l1  l3
```

The relay uses the room ID in both name fields until it reads the game's area ID.
Unity's Y increases upward, so the renderer inverts it for the screen.
The relay reports controller changes immediately and includes both button states with each update.
The `HKMAP/2` room feed clears the pin after it disconnects or goes silent for 1.5 seconds.

The optional [demo feed](tools/demo-feed.py) uses `HKMAP/1`.
Its coordinates are fractions of an optional imported image, from the upper-left corner.
It connects to the workstation's port 42681 when you set up an ADB forward to port 42681 on the Thor.

For live stats, `HKMAP/4` adds eight decimal counters to `HKMAP/3`. Version `HKMAP/5` adds current Geo. [Protocol details](docs/architecture.md#3-carry-positions-and-images-to-android)
The regional protocol sends a position record, then an image record for an owned area when its art is available.
Its positions and room bounds use fractions of the full image from the upper-left corner.
A dash pair means the player or Shade projection is unavailable.
Passages are directed records between rooms that the source confirms are visible and usable.
After the layout records, the receiver reads exactly the declared number of PNG bytes before parsing the next position record.
A pinned regional map stays on the lower screen through room loads. If the feed disconnects or goes quiet for 1.5 seconds, the map dims and shows **Map paused**. It resumes automatically with the same save session. **Unpin** still works while paused.

```text
HKMAP/5      program_id  build_id  area  room  x  y  l1  l3  session  revision  owned  life  shade_room  shade_x  shade_y  health  max_health  base_masks  lifeblood  soul  max_soul  reserve  max_reserve  geo
HKMAP/4      program_id  build_id  area  room  x  y  l1  l3  session  revision  owned  life  shade_room  shade_x  shade_y  health  max_health  base_masks  lifeblood  soul  max_soul  reserve  max_reserve
HKMAP/3      program_id  build_id  area  room  x  y  l1  l3  session  revision  owned  life  shade_room  shade_x  shade_y
HKMAP/IMAGE  program_id  build_id  session  area  revision  png_bytes  room_count  passage_count
room  left  top  right  bottom
from_room  to_room
<PNG bytes>
```

The optional [Switch NRO probe](tools/switch-probe/probe.c) verified that a separate Switch homebrew title could connect to the app port through stock Eden.
It uses libnx, the Switch homebrew library for services such as sockets and controller input.
The live game patch and Thor relay do not depend on libnx.
See the [Thor position tests](work-explanation.md#2-prove-the-connection-and-find-the-live-position).

</details>
