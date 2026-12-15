# HK Map Atlas features

Updated December 14, 2026 for the local 0.4.2 build. Tested on an AYN Thor with Android 13, Eden `1f6734c` and Hollow Knight Switch `1.3.2.9`. The build uses the four-file **HK Map Live** add-on, the relay and **HK Map Atlas**.

**Start here.** Enable the lower display in Atlas and press **Open on bottom screen**. Resume Eden if it shows a play button. The first owned map pins automatically. Equip Wayward Compass for your marker and directions. Hold L1 and click L3 to pin again after unpinning. After a reboot, start the relay again over ADB. See [device setup](agent-setup.md).

## What works

| Feature | Behavior and evidence | Where to look |
| --- | --- | --- |
| Pin and follow | The upper display keeps the game. **Follow** centers your Knight. Drag or pinch to leave follow mode. **Reset** fits the map. Verified reopening after an APK update. | [SetupActivity.openMap](src/dev/hkmap/companion/SetupActivity.java#L138), [MapService.onStartCommand](src/dev/hkmap/companion/MapService.java#L72), [MapSession.requestOpen](src/dev/hkmap/companion/MapSession.java#L291) |
| Automatic capture | The patch asks Quick Map for the current area, captures it first, then renders remaining owned areas in the background. It uses the save's visibility and pins. Verified 11 of 11 owned maps from a Crystal Peak bench. | [resolve_area](tools/live/resolve-area.c#L156), [prepare_region](tools/live/capture-region.c#L62), [select_tile](tools/live/capture-region.c#L225), [project_marker](tools/live/project.c#L78) |
| Cache | Space for all 14 roots. Current session and map revision only. An APK restart can recover images from a running relay. A fresh game session rebuilds the cache. | [MapSession.MAP_CACHE_SIZE](src/dev/hkmap/companion/MapSession.java#L14), [MapService.showRegion](src/dev/hkmap/companion/MapService.java#L402), [relay image cache](tools/live/relay.go#L550) |
| World | **World** shows the charted parts of Hallownest. Tap a name or area to zoom, drag to pan, pinch up to 8×, **Reset** to fit, **Return** for the active area. Names scale within a small range and hide on collision. Verified overview, Forgotten Crossroads zoom, return and marker placement. | [WorldAtlas.compose](src/dev/hkmap/companion/WorldAtlas.java#L28), [AtlasInk.clean](src/dev/hkmap/companion/AtlasInk.java#L18), [WorldAtlas.draw](src/dev/hkmap/companion/WorldAtlas.java#L105), [moth border](src/dev/hkmap/companion/AtlasPaper.java#L52) |
| Movement | Up to 128 recent dots fade over 18 seconds. Standing still adds no duplicate dots. Verified movement and fading near the bench. | [MapSession.receive](src/dev/hkmap/companion/MapSession.java#L140), [recent](src/dev/hkmap/companion/MapSession.java#L271), [drawRegionTrail](src/dev/hkmap/companion/MapService.java#L1145) |
| Tap for directions | On the current area, tap a mapped room. A gold line leads to the selected point. The arrow shows the next direction. **Next route** cycles up to three recorded paths where available. **Cancel** clears the line. Verified a one-room route. | [onTouchEvent](src/dev/hkmap/companion/MapService.java#L823), [RegionMap.routes](src/dev/hkmap/companion/RegionMap.java#L148), [RoomGuide.plan](src/dev/hkmap/companion/RoomGuide.java#L124), [drawGuide](src/dev/hkmap/companion/MapService.java#L1081) |
| Route progress | Both tap and Shade guides shorten as you pass a bend, then grow back when you retrace it. Each position matches the nearest segment in the active room. Within 12 pixels on the 1080p capture, the outgoing leg wins. Zoom does not change this distance. Only a scene change advances the room count. | [Plan.locate](src/dev/hkmap/companion/RoomGuide.java#L90), [updateProgress](src/dev/hkmap/companion/MapService.java#L724), [testRouteProgress](tests/MapTest.java#L272) |
| Room transitions | The guide accepts the Knight up to 12 capture pixels outside the current room. The arrow points through the door. A missing position can hold the last view for up to 750 ms. A disconnected feed or 1.5 seconds of silence dims the pinned map with **Map paused**. It resumes on the same session. **Unpin** still works. | [RegionMap.tracksKnight](src/dev/hkmap/companion/RegionMap.java#L139), [MapSession.visibleMap](src/dev/hkmap/companion/MapSession.java#L199), [MapService.refresh](src/dev/hkmap/companion/MapService.java#L227), [testDoorways](tests/MapTest.java#L297) |
| Shade | Tap the dark marker or **Route to Shade** to find the Shade left after a death. A visible mapped room and an active Shade in this area are required. The line ends at its native position. Verified four room changes from `Mines_18` via `11 → 13 → 20` to `Mines_23` on the map. The actual recovery remains untested. | [capture state](tools/live/capture-state.inc#L48), [relay shade](tools/live/relay.go#L776), [controls](src/dev/hkmap/companion/MapService.java#L576), [fitGuide](src/dev/hkmap/companion/MapService.java#L728), [drawShade](src/dev/hkmap/companion/MapService.java#L1053) |
| Previous life | The relay infers a new life from zero health followed by positive health. **Previous life** needs a matching trail and a visible Shade. Last two lives, up to 4,096 samples each, in memory. The button appeared after a respawn on the Thor. The full trail still needs a live check. Restarting or updating Atlas clears both trails. | [relay update](tools/live/relay.go#L750), [MapSession.receive](src/dev/hkmap/companion/MapSession.java#L140), [TestLiveAtlas](tools/live/relay_test.go#L177) |

**0.4.2 check.** On the Thor, pausing the relay for 2.1 seconds left the dimmed map and Shade guide visible. Both resumed automatically. The installed APK matched the local build. A replay of eight recorded Crystal Peak crossings, including both directions between `Mines_18` and `Mines_11`, kept the guide available for all 120 samples. One sample used the last valid position. The old room check rejected 67 samples. A live walk through these doors on the updated build remains untested. Automated tests also cover a three-second stall, a repeated image on reconnect, loss of the Shade, a new life and unpinning.

**0.4.1 check.** In Crystal Peak, the old guide pointed left at a passed bend. The updated Thor displayed **Head right** with two rooms left to the Shade. Replaying 690 logged positions from `Mines_13` through the guide gave the correct heading on all 563 samples checked along the rightward stretch. The line shortened at the bend three times and restored the bend twice. Backtracking was verified by replay.

## Limits and data

- **Room directions.** Only recorded, directed crossings between mapped rooms in the active area qualify. The line estimates bends from the artwork. Doors, jumps, keys, powers, one-way changes, Stag travel and routes across areas need more data. A missing route means the graph lacks evidence. The player may still be able to get there. A world tap zooms.
- **Artwork.** World trims detached letters and arrows from a working copy. Small detached details can disappear. Some names attached to landmarks can still scale with the art. The live area keeps the original Quick Map labels. A zoomed room can look soft at high magnification.
- **Memory.** A 1920 × 1080 four-byte image is 7.91 MiB. Five decoded images take 39.55 MiB, all 14 take 110.74 MiB. The app holds two recent full images. All 11 compressed maps in the test took 2.78 MiB per cache in the relay and app. World additionally holds cropped tiles while open. Rendering buffers and temporary decoding add to these numbers.
- **Route storage.** The pictures supply the visual map. The graph stores room connections. The relay recorded 55 distinct directed crossings in 1,404 bytes from a local log. Each record has a one-byte profile, root, two name lengths and two room IDs. The import is optional. New crossings live in RAM until a new session. Reuse an import only for the save it came from. [Crossing filter](tools/live/relay.go#L654) · [Binary writer](tools/live/relay.go#L671) · [Reader](tools/live/relay.go#L696).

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

## Proposed journal

No journal or external data download ships in this build. Track grubs, Dreamers, powers such as Mothwing Cloak, Crystal Heart and Monarch Wings, plus local fauna and area notes. Use verified Switch save flags for progress. Hide a boss behind `???` until a saved defeat or a fight-specific event confirms the encounter. A room visit alone is insufficient. After confirmation, reveal the name, portrait, location and a short description. Use original or licensed assets.

For battle history, distinguish prior victories from attempts observed since tracking began. An example entry might read “3 recorded attempts · 2 falls · cleared on attempt 3 · best clear 1 min 42 s.” Leave historical counts and times unknown when the save supplies only a defeat flag.

## Design and history

[Route design](features/route.md) · [Shade recovery design](features/death-route.md) · [Architecture and protocol](docs/architecture.md) · [Earlier product design](docs/product-design.md) · [Implementation history](work-explanation.md) · [Agent workflow](AGENTS.md)

## Area journal

[AreaJournal.areas](src/dev/hkmap/companion/AreaJournal.java#L159) shows the current area first, followed by mapped areas. Other areas stay hidden behind a count. The [catalog](src/dev/hkmap/companion/AreaJournal.java#L18) covers all 14 roots and 49 creatures. [AreaJournal.fields](src/dev/hkmap/companion/AreaJournal.java#L148) tracks 48 species by saved defeat anywhere. Crawlid is informational. [Sources and limits](features/area-journal.md).

**Local checks.** Java 17 tests passed for [spoiler protection](tests/AreaJournalTest.java#L36), [all 14 roots](tests/AreaJournalTest.java#L47) and [individual flags](tests/AreaJournalTest.java#L83). All 62 keys were booleans in one Switch sample. Live unlocks and defeat updates still need a device check.

## Knight journal

[Profile](src/dev/hkmap/companion/KnightJournal.java#L79) shows saved stats, grubs, rewards and Dreamer seals. The [Abilities page](src/dev/hkmap/companion/KnightJournal.java#L146) lists 19 powers, spells and arts. [Inventory](src/dev/hkmap/companion/KnightJournal.java#L190) tracks supplies, keys, relics and map tools. The [Charms page](src/dev/hkmap/companion/KnightJournal.java#L300) puts equipped charms first and tracks alternate forms in the same 40 slots.

Values can lag behind play until the next save. Missing data stays unknown. One local Switch snapshot supplied all 221 scalar fields. [Java 17 tests](tests/KnightJournalTest.java#L13) passed for partial saves, upgrades, key use, rewards and charm states. Quest transitions and alternate forms still need device checks. [Field evidence and test steps](features/knight-journal.md)

## Boss journal

[BossJournal.bosses](src/dev/hkmap/companion/BossJournal.java#L215) groups 47 fights by victory, encounter or `???`. A room visit or unlocked arena reveals nothing. Switch 1.3.2.9 has 40 of these fights. The seven Godmaster entries stay hidden on that patch. Only two dream fights store win counts. Attempts, falls and times remain unknown. [Save fields](src/dev/hkmap/companion/BossJournal.java#L202) · [Decision rules](src/dev/hkmap/companion/BossJournal.java#L233) · [Evidence and limits, includes spoilers](features/boss-journal.md)

**Automated.** Java 17 [BossJournalTest.main](tests/BossJournalTest.java#L13) passed for 47 entries, 44 Hall of Gods statues and 222 save keys. **Offline.** One read-only Switch save yielded 12 victories and 35 hidden entries. **Device.** Fight triggers and profile changes still need live checks.

## NPC journal

[NpcJournal.npcs](src/dev/hkmap/companion/NpcJournal.java#L200) lists known residents and travellers first. [The catalog](src/dev/hkmap/companion/NpcJournal.java#L62) covers 39 entries across both game modes. Open shops can appear anonymously. Unconfirmed people stay behind `???`. Locations are general clues. They do not track movement. [Sources and limits](features/npc-journal.md).

**Local checks.** Java 17 tests passed for [privacy and order](tests/NpcJournalTest.java#L18), [milestones](tests/NpcJournalTest.java#L37), [numeric limits](tests/NpcJournalTest.java#L50) and [all 72 fields](tests/NpcJournalTest.java#L65). Field types matched one Switch sample. Live interaction updates still need a device check.

## Charm illustrations

[CharmInk.draw](src/dev/hkmap/companion/CharmInk.java#L117) draws original enamel miniatures in a transparent 64 × 64 square. [Eight settings](src/dev/hkmap/companion/CharmInk.java#L21), [twelve gem colors](src/dev/hkmap/companion/CharmInk.java#L35) and [hand-drawn symbols](src/dev/hkmap/companion/CharmInk.java#L166) cover the 40 slots, six alternate forms and two labels for uncertain forms. The caller controls size and dimming. Unknown names return false without drawing.

**Checks.** Compiled against Android 35. [CharmInkTest.main](tests/CharmInkTest.java#L9) passed for all 48 names and rejected unrelated entries. A local Java2D preview checked the drawings at 38, 80 and 112 pixels and confirmed the canvas transform stayed intact. Android rendering and dimming still need a device check.

## Boss illustrations

[BossInk.draw](src/dev/hkmap/companion/BossInk.java#L30) draws an original portrait for each of the [47 revealed boss names](src/dev/hkmap/companion/BossInk.java#L57). It uses a transparent 64-unit square. The caller sets the size. Hidden entries and unknown names draw nothing. The [path cache](src/dev/hkmap/companion/BossInk.java#L42) holds only requested designs and keeps no progress or save data.

**Automated.** Compiled with Java 17 and Android 35. [BossInkTest.main](tests/BossInkTest.java#L10) passed for the full roster and hidden names. **Desktop preview.** A temporary Java2D renderer checked the shapes at 38 and 80 pixels. All 94 renders were distinct and stayed in bounds. **Device.** Android rendering at both sizes still needs a live check.
