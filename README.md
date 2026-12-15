# HK Map Atlas

Play Hollow Knight on the main screen of an Android handheld. Keep a live map, directions and a Field Journal on the second screen. Atlas builds the map from the areas you own in your game.

**[Download HK Map Atlas for Eden](https://github.com/alam-zishan/hk-map/releases/latest/download/HK-Map-Atlas.zip)** · [SHA-256](https://github.com/alam-zishan/hk-map/releases/latest/download/HK-Map-Atlas.zip.sha256) · [Release notes](https://github.com/alam-zishan/hk-map/releases/latest) · [Setup guide](docs/quick-start.md)

| Upper display | Lower display |
| --- | --- |
| ![Hollow Knight gameplay in Royal Waterways](docs/images/hk-map-upper.png) | ![HK Map pinned in Royal Waterways with the Knight marker near Ancient Basin](docs/images/hk-map-lower.png) |

## Get started

Tested on AYN Thor with Android 13, Eden `1f6734c` and the Switch version of Hollow Knight `1.3.2.9`. Other ARM64 Android 13+ devices need an independent second display, compatible Eden logs and ADB shell access. Desktop Eden, mirrored screens and other game builds are unsupported.

1. Enable USB debugging and both displays. Connect to a computer with Python 3.10+ and [ADB](https://developer.android.com/tools/releases/platform-tools).
2. In Eden, set Hollow Knight’s **Graphics → Advanced → GPU Mode** to **Accurate**. Run your own copy of the game once, then exit emulation to the library.
3. Extract **HK-Map-Atlas.zip**. From the folder containing `setup.py`, run `python3 setup.py` on macOS or Linux, or `py -3 setup.py` on Windows. Use the complete release archive. The source ZIP and the four Eden patches alone cannot run the companion.
4. Enable the bottom-screen map in Atlas and tap **Open on bottom screen**. Check **HK Map Live** in Eden’s add-ons, load your save and equip Wayward Compass. The first owned map pins automatically.

After a device reboot, run `python3 setup.py start` or `py -3 setup.py start` before launching the game. You can disconnect the computer while playing. No root, compiler, account, custom map images or route imports are required.

## Explore Hallownest

- **Area and World** show owned maps. Follow the Knight, zoom and pan, or tap an area name in World to open its guide. Recent footsteps fade over 18 seconds.
- **Directions** shorten as you advance and grow again when you backtrack. A gold line follows recorded crossings. A blue line includes estimated connections. Routes stay inside the active area and cannot guarantee a gate is open or a jump is possible.
- **Shade** guides you to the visible Shade in the current area. **Previous life** can replay a matching trail recorded during the session.
- **Field Journal** shows live health, Soul and Geo alongside saved progress, abilities, inventory, charms, bosses, NPCs and area notes. Hints are optional. Unconfirmed encounters stay hidden by default.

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

Drag or pinch to leave Follow. Controller input is optional. Hold a toolbar icon to see its label.

## Privacy and removal

Atlas uses local Android helpers. The relay reads game telemetry, Eden’s log and optional controller buttons. The read-only journal uses the active save slot. Run setup with `--no-journal` to skip it. No game, keys, saves, captured maps or personal route history are included in the download. See [permissions, troubleshooting and removal](agent-setup.md#removal-and-rollback).

## Project guides

- [Current features, evidence and limits](FEATURES.md)
- [Installation, device checks and source builds](agent-setup.md)
- [Design](docs/product-design.md) and [architecture and data formats](docs/architecture.md)
- [Routing](features/route.md), [performance measurements](docs/performance.md) and [development history](work-explanation.md)

## Credits and license

HK Map code and documentation use the [MIT License](LICENSE). The journal includes original illustrations drawn in code. [Room connections](assets/passages.txt) derive from [RandomizerMod](https://github.com/homothetyhk/RandomizerMod/tree/cad3d5a7b73ed3ddf4af43795b20c23ced14bb4c) under [LGPL-2.1](assets/LICENSE-RandomizerMod.txt). The [generator](tools/prepare-passages.py) records the source and conversion.

This is an independent fan project. Hollow Knight and in-game artwork belong to their respective rights holders.
