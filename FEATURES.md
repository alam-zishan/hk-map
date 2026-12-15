# HK Map Atlas features

Updated December 14, 2026 for the local 0.6.0 build. Tested on an AYN Thor with Android 13, Eden `1f6734c` and Hollow Knight Switch `1.3.2.9`. The build uses the four-file **HK Map Live** add-on, the relay, **HK Map Atlas** and an optional read-only journal helper.

**Start here.** Enable the lower display in Atlas and press **Open on bottom screen**. Resume Eden if it shows a play button. The first owned map pins automatically. Equip Wayward Compass for your marker and directions. Hold L1 and click L3 to pin again after unpinning. After a reboot, start the relay and journal reader again over ADB. See [device setup](agent-setup.md).

## What works

| Feature | Behavior and evidence | Where to look |
| --- | --- | --- |
| Pin and follow | The upper display keeps the game. **Follow** centers your Knight. Drag or pinch to leave follow mode. **Reset** fits the map. Verified reopening after an APK update. | [SetupActivity.openMap](src/dev/hkmap/companion/SetupActivity.java#L138), [MapService.onStartCommand](src/dev/hkmap/companion/MapService.java#L77), [MapSession.requestOpen](src/dev/hkmap/companion/MapSession.java#L292) |
| Automatic capture | The patch asks Quick Map for the current area, captures it first, then renders remaining owned areas in the background. It uses the save's visibility and pins. Verified 11 of 11 owned maps from a Crystal Peak bench. | [resolve_area](tools/live/resolve-area.c#L156), [prepare_region](tools/live/capture-region.c#L62), [select_tile](tools/live/capture-region.c#L225), [project_marker](tools/live/project.c#L78) |
| Cache | Space for all 14 roots. Current session and map revision only. An APK restart can recover images from a running relay. A fresh game session rebuilds the cache. | [MapSession.MAP_CACHE_SIZE](src/dev/hkmap/companion/MapSession.java#L14), [MapService.showRegion](src/dev/hkmap/companion/MapService.java#L431), [relay image cache](tools/live/relay.go#L580) |
| World | **World** shows the charted parts of Hallownest. Tap a name or area to zoom, drag to pan, pinch up to 8×, **Reset** to fit, **Return** for the active area. Names scale within a small range and hide on collision. Verified overview, Forgotten Crossroads zoom, return and marker placement. | [WorldAtlas.compose](src/dev/hkmap/companion/WorldAtlas.java#L28), [AtlasInk.clean](src/dev/hkmap/companion/AtlasInk.java#L18), [WorldAtlas.draw](src/dev/hkmap/companion/WorldAtlas.java#L105), [moth border](src/dev/hkmap/companion/AtlasPaper.java#L52) |
| Movement | Up to 128 recent dots fade over 18 seconds. Standing still adds no duplicate dots. Verified movement and fading near the bench. | [MapSession.receive](src/dev/hkmap/companion/MapSession.java#L141), [recent](src/dev/hkmap/companion/MapSession.java#L272), [drawRegionTrail](src/dev/hkmap/companion/MapService.java#L1174) |
| Tap for directions | On the current area, tap a mapped room. A gold line leads to the selected point. The arrow shows the next direction. **Next route** cycles up to three recorded paths where available. **Cancel** clears the line. Verified a one-room route. | [onTouchEvent](src/dev/hkmap/companion/MapService.java#L852), [RegionMap.routes](src/dev/hkmap/companion/RegionMap.java#L148), [RoomGuide.plan](src/dev/hkmap/companion/RoomGuide.java#L124), [drawGuide](src/dev/hkmap/companion/MapService.java#L1110) |
| Route progress | Both tap and Shade guides shorten as you pass a bend, then grow back when you retrace it. Each position matches the nearest segment in the active room. Within 12 pixels on the 1080p capture, the outgoing leg wins. Zoom does not change this distance. Only a scene change advances the room count. | [Plan.locate](src/dev/hkmap/companion/RoomGuide.java#L90), [updateProgress](src/dev/hkmap/companion/MapService.java#L753), [testRouteProgress](tests/MapTest.java#L272) |
| Room transitions | The guide accepts the Knight up to 12 capture pixels outside the current room. The arrow points through the door. A missing position can hold the last view for up to 750 ms. A disconnected feed or 1.5 seconds of silence dims the pinned map with **Map paused**. It resumes on the same session. **Unpin** still works. | [RegionMap.tracksKnight](src/dev/hkmap/companion/RegionMap.java#L139), [MapSession.visibleMap](src/dev/hkmap/companion/MapSession.java#L200), [MapService.refresh](src/dev/hkmap/companion/MapService.java#L248), [testDoorways](tests/MapTest.java#L297) |
| Shade | Tap the dark marker or **Route to Shade** to find the Shade left after a death. A visible mapped room and an active Shade in this area are required. The line ends at its native position. Verified four room changes from `Mines_18` via `11 → 13 → 20` to `Mines_23` on the map. The actual recovery remains untested. | [capture state](tools/live/capture-state.inc#L58), [relay shade](tools/live/relay.go#L806), [controls](src/dev/hkmap/companion/MapService.java#L605), [fitGuide](src/dev/hkmap/companion/MapService.java#L757), [drawShade](src/dev/hkmap/companion/MapService.java#L1082) |
| Previous life | The relay infers a new life from zero health followed by positive health. **Previous life** needs a matching trail and a visible Shade. Last two lives, up to 4,096 samples each, in memory. The button appeared after a respawn on the Thor. The full trail still needs a live check. Restarting or updating Atlas clears both trails. | [relay update](tools/live/relay.go#L780), [MapSession.receive](src/dev/hkmap/companion/MapSession.java#L141), [TestLiveAtlas](tools/live/relay_test.go#L177) |
| Field Journal | **Journal** opens eight pages. Tap the top-left button to hide or restore the menu. Atlas remembers the setting. **Map** stays at the upper right and returns to the current route. Tap a list row for notes and larger art. | [MapService.buildPanel](src/dev/hkmap/companion/MapService.java#L124), [collapse](src/dev/hkmap/companion/JournalView.java#L117), [JournalView.select](src/dev/hkmap/companion/JournalView.java#L198), [entries](src/dev/hkmap/companion/JournalView.java#L329) |
| Knight | A central portrait sits between health masks and a Soul meter. Health, base masks, Lifeblood, Soul and reserve use one live sample. The Nail drawing, tier and base damage come from the last save. | [KnightPanel.onDraw](src/dev/hkmap/companion/KnightPanel.java#L85), [KnightJournal.status](src/dev/hkmap/companion/KnightJournal.java#L149), [readVitals](tools/live/relay.go#L109) |
| Progress | Saved Journey, grubs and rewards, Dreamer seals and Hunter’s Journal counts. The top row summarizes grubs, seals and charms. | [progress](src/dev/hkmap/companion/KnightJournal.java#L79), [overview](src/dev/hkmap/companion/JournalView.java#L294), [test](tests/KnightJournalTest.java#L45) |
| Boss hints | In **Bosses**, turn on **Info mode** to see unconfirmed names and clues. Hints never earn a victory or reveal a portrait. Leaving the page switches hints off. | [BossJournal.switchBosses](src/dev/hkmap/companion/BossJournal.java#L220), [hints](src/dev/hkmap/companion/BossJournal.java#L283), [testCoverage](tests/BossJournalTest.java#L131) |

**0.6.0 device check.** Reloaded slot 1 through Eden. The upper display and **Knight** both showed seven full masks and empty Soul at the Crystal Peak bench. The live frame reported 7/7 health, 0 Lifeblood, 0/66 Soul and 0/33 reserve. The save still had 0 health. Checked the Channelled Nail with 13 base damage, both menu widths, and **Progress** with 47% completion, 13/46 grubs, 1/3 seals and 20/40 charms. The new capture log matched all 11 owned roots. The APK, relay and four patches matched the local binaries.

**0.6.0 automated checks.** [Knight status tests](tests/KnightJournalTest.java#L70) cover stationary changes, pause, resume, a different slot, saved fallback, all five Nail tiers and invalid frames. [Relay tests](tools/live/relay_test.go#L246) cover nonzero Lifeblood, Soul and reserve, zero health and invalid readings. All Java and Go tests passed. Eight recorded crossings retained the guide for 120/120 samples. Changes to Lifeblood and reserve during play still need a device check.

**0.5.0 device check.** Opened all seven pages on the Thor. Slot 1 showed 47% completion, 13 of 46 grubs, one broken seal, 20 charms and 12 confirmed boss victories. Info mode kept the count at 12 of 40. Confirmed the toggle resets after changing pages. Checked centered menu labels, illustrated rows, expanded notes, dimmed missing items and scrolling. Returned from the journal to the same Crystal Peak Shade route and zoom. Both installed binaries matched the local builds. Save writes and switching slots during play still need live checks.

**0.4.2 check.** On the Thor, pausing the relay for 2.1 seconds left the dimmed map and Shade guide visible. Both resumed automatically. The installed APK matched the local build. A replay of eight recorded Crystal Peak crossings, including both directions between `Mines_18` and `Mines_11`, kept the guide available for all 120 samples. One sample used the last valid position. The old room check rejected 67 samples. A live walk through these doors on the updated build remains untested. Automated tests also cover a three-second stall, a repeated image on reconnect, loss of the Shade, a new life and unpinning.

**0.4.1 check.** In Crystal Peak, the old guide pointed left at a passed bend. The updated Thor displayed **Head right** with two rooms left to the Shade. Replaying 690 logged positions from `Mines_13` through the guide gave the correct heading on all 563 samples checked along the rightward stretch. The line shortened at the bend three times and restored the bend twice. Backtracking was verified by replay.

## Limits and data

- **Room directions.** Only recorded, directed crossings between mapped rooms in the active area qualify. The line estimates bends from the artwork. Doors, jumps, keys, powers, one-way changes, Stag travel and routes across areas need more data. A missing route means the graph lacks evidence. The player may still be able to get there. A world tap zooms.
- **Artwork.** World trims detached letters and arrows from a working copy. Small detached details can disappear. Some names attached to landmarks can still scale with the art. The live area keeps the original Quick Map labels. A zoomed room can look soft at high magnification.
- **Memory.** A 1920 × 1080 four-byte image is 7.91 MiB. Five decoded images take 39.55 MiB, all 14 take 110.74 MiB. The app holds two recent full images. All 11 compressed maps in the test took 2.78 MiB per cache in the relay and app. World additionally holds cropped tiles while open. Rendering buffers and temporary decoding add to these numbers.
- **Route storage.** The pictures supply the visual map. The graph stores room connections. The relay recorded 55 distinct directed crossings in 1,404 bytes from a local log. Each record has a one-byte profile, root, two name lengths and two room IDs. The import is optional. New crossings live in RAM until a new session. Reuse an import only for the save it came from. [Crossing filter](tools/live/relay.go#L684) · [Binary writer](tools/live/relay.go#L701) · [Reader](tools/live/relay.go#L726).

## How to verify capture

1. Use [agent setup](agent-setup.md) with a fresh relay log. Wait for the last `Received` record. The verified save took 16 seconds from first capture to last.
2. Compare the chosen save's ownership flags with the profile, revision, image names and root offsets in the log. Use the exact path to one save. The [checker](tools/verify-atlas.py) only reads the save on standard input.

   ```sh
   adb -s "$SERIAL" pull /data/local/tmp/hk-map-atlas.log build/atlas.log
   adb -s "$SERIAL" exec-out cat "$SAVE_FILE" | python3 tools/verify-atlas.py build/atlas.log
   ```

3. Inspect each picture. The 11 owned maps passed. Resting Grounds (`0xd8`) includes Blue Lake and the City of Tears exit. An earlier build counted the wrong image from `0xd0`. Test a deliberately incorrect root and check that the verifier fails. The current save does not own Howling Cliffs, Fog Canyon or Queen’s Gardens. Capturing those three needs another test.
4. For full coverage use a test save to cross each area boundary, buy missing maps, add a new room at a bench, reload, change saves, die, and reclaim a Shade. Verify the artwork and markers against the in-game map before and after each change. These live checks remain open.
5. Run `sh build.sh` and `go test tools/live/relay.go tools/live/relay_test.go`. [Atlas tests](tests/MapTest.java#L191) · [Artwork tests](tests/MapTest.java#L228) · [Line tests](tests/MapTest.java#L247) · [Crossing tests](tools/live/relay_test.go#L227).

## Journal reader

An optional [read-only helper](tools/journal/read.go#L21) reads the matching Switch slot in one selected Eden user directory. Only the [companion UID](tools/journal/server_linux.go#L15) can request values. The [snapshot parser](src/dev/hkmap/companion/JournalSnapshot.java#L17) checks slot and message boundaries. Go and [Java tests](tests/JournalSnapshotTest.java#L15) cover malformed, truncated and mismatched data. [Start the reader](tools/start-journal.sh) after each reboot.

The [app reader](src/dev/hkmap/companion/JournalReader.java#L24) requests numbers and booleans every five seconds while the journal is open. A new session closes the journal. Geo, abilities and encounters can lag behind play. The area page also uses the current location. The [renderer](src/dev/hkmap/companion/JournalView.java#L233) can display live Knight stats without a reader. The Nail and saved pages need the reader. The [art view](src/dev/hkmap/companion/JournalArt.java#L18) scales [items and powers](src/dev/hkmap/companion/ItemInk.java#L48) and [residents](src/dev/hkmap/companion/ResidentInk.java#L76) from 38 to 80 dp. The app bundles original notes and illustrations. It downloads nothing.

**Art and regression checks.** An offscreen render on the Thor produced 190 distinct illustrations. Each fit within its 64-unit square, including its outline. Java tests and the Go tests for the reader and relay passed. The eight recorded doorway crossings still covered all 120 samples.

## Area journal

[AreaJournal.areas](src/dev/hkmap/companion/AreaJournal.java#L159) shows the current area first, followed by mapped areas. Other areas stay hidden behind a count. The [catalog](src/dev/hkmap/companion/AreaJournal.java#L18) covers all 14 roots and 49 creatures. [AreaJournal.fields](src/dev/hkmap/companion/AreaJournal.java#L148) tracks 48 species by saved defeat anywhere. Crawlid is informational. [Sources and limits](features/area-journal.md).

**Local checks.** Java 17 tests passed for [spoiler protection](tests/AreaJournalTest.java#L36), [all 14 roots](tests/AreaJournalTest.java#L47) and [individual flags](tests/AreaJournalTest.java#L83). All 62 keys were booleans in one Switch sample. Live unlocks and defeat updates still need a device check.

## Knight journal

Install the 0.6.0 patch, relay and APK together. [Capture](tools/live/capture-state.inc#L47) and [the relay](tools/live/relay.go#L845) supply [live frames](src/dev/hkmap/companion/MapSession.java#L34). The Knight page labels the meters **Live**, **Paused** during a feed stall, or **Last save** with a legacy feed. A missing value shows a question mark. The time in the header always refers to the save. [Protocol](docs/architecture.md#3-carry-positions-and-images-to-android)

[Progress](src/dev/hkmap/companion/KnightJournal.java#L79) shows saved stats, grubs, rewards and Dreamer seals. The [Abilities page](src/dev/hkmap/companion/KnightJournal.java#L174) lists 19 powers, spells and arts. [Inventory](src/dev/hkmap/companion/KnightJournal.java#L218) tracks supplies, keys, relics and map tools. The [Charms page](src/dev/hkmap/companion/KnightJournal.java#L328) puts equipped charms first and tracks alternate forms in the same 40 slots.

These pages can lag behind play until the next save. Missing data stays unknown. One local Switch snapshot supplied all 221 scalar fields. The 0.6.0 model produced 112 list rows plus the Knight panel. [Java 17 tests](tests/KnightJournalTest.java#L13) passed for partial saves, upgrades, key use, rewards and charm states. Quest transitions and alternate forms still need device checks. [Field evidence and test steps](features/knight-journal.md)

## Boss journal

[BossJournal.bosses](src/dev/hkmap/companion/BossJournal.java#L215) groups 47 fights by victory, encounter or `???`. A room visit or unlocked arena reveals nothing. Switch 1.3.2.9 has 40 of these fights. The Switch page excludes seven Godmaster fights from its list and total. Only two dream fights store win counts. Attempts, falls and times remain unknown. [Save fields](src/dev/hkmap/companion/BossJournal.java#L202) · [Decision rules](src/dev/hkmap/companion/BossJournal.java#L251) · [Evidence and limits, includes spoilers](features/boss-journal.md)

**Automated.** Java 17 [BossJournalTest.main](tests/BossJournalTest.java#L13) passed for 47 entries, 44 Hall of Gods statues and 222 save keys. **Offline.** One read-only Switch save yielded 12 victories, 28 hidden entries in the supported roster and seven unavailable fights. **Device.** Fight triggers and profile changes still need live checks.

## NPC journal

[NpcJournal.npcs](src/dev/hkmap/companion/NpcJournal.java#L200) lists known residents and travellers first. [The catalog](src/dev/hkmap/companion/NpcJournal.java#L62) covers 39 entries across both game modes. Open shops can appear anonymously. Unconfirmed people stay behind `???`. Locations are general clues. They do not track movement. [Sources and limits](features/npc-journal.md).

**Local checks.** Java 17 tests passed for [privacy and order](tests/NpcJournalTest.java#L18), [milestones](tests/NpcJournalTest.java#L37), [numeric limits](tests/NpcJournalTest.java#L50) and [all 72 fields](tests/NpcJournalTest.java#L65). Field types matched one Switch sample. Live interaction updates still need a device check.

## Charm illustrations

[CharmInk.draw](src/dev/hkmap/companion/CharmInk.java#L117) draws original enamel miniatures in a transparent 64 × 64 square. [Eight settings](src/dev/hkmap/companion/CharmInk.java#L21), [twelve gem colors](src/dev/hkmap/companion/CharmInk.java#L35) and [hand-drawn symbols](src/dev/hkmap/companion/CharmInk.java#L166) cover the 40 slots, six alternate forms and two labels for uncertain forms. The caller controls size and dimming. Unknown names return false without drawing.

**Checks.** Compiled against Android 35. [CharmInkTest.main](tests/CharmInkTest.java#L9) passed for all 48 names and rejected unrelated entries. A local Java2D preview checked the drawings at 38, 80 and 112 pixels and confirmed the canvas transform stayed intact. Verified compact, enlarged and dimmed icons on the Thor.

## Boss illustrations

[BossInk.draw](src/dev/hkmap/companion/BossInk.java#L30) draws an original portrait for each of the [47 revealed boss names](src/dev/hkmap/companion/BossInk.java#L57). It uses a transparent 64-unit square. The caller sets the size. Hidden entries and unknown names draw nothing. The [path cache](src/dev/hkmap/companion/BossInk.java#L42) holds only requested designs and keeps no progress or save data.

**Automated.** Compiled with Java 17 and Android 35. [BossInkTest.main](tests/BossInkTest.java#L10) passed for the full roster and hidden names. **Desktop preview.** A temporary Java2D renderer checked the shapes at 38 and 80 pixels. All 94 renders were distinct and stayed in bounds. **Device.** Checked both sizes in the journal and rendered every face offscreen on the Thor.

## Design and history

[Route design](features/route.md) · [Shade recovery design](features/death-route.md) · [Architecture and protocol](docs/architecture.md) · [Earlier product design](docs/product-design.md) · [Implementation history](work-explanation.md) · [Agent workflow](AGENTS.md)
