# Atlas performance on the AYN Thor

Measured December 14, 2026 on Android 13 with an Adreno 740, Eden `1f6734c` and Hollow Knight `1.3.2.9`. The Knight stayed at the Crystal Peak bench in slot 1 throughout. The upper display ran the game. The lower display ran HK Map Atlas. Both the app and relay were upgraded from 0.7.0 to 0.7.1. The game patch was unchanged.

## What the counters mean

- **CPU** uses process user and kernel time from `/proc/PID/stat`. 100% equals one fully occupied core. Eden, Atlas, relay, its child processes and the journal reader form the combined number. Android's compositor is measured separately.
- **RAM** is the proportional share of physical memory reported by `dumpsys meminfo` at the end of each window, in MiB. It includes the process's graphics allocation. Treat each reading as a snapshot. Do not add graphics or RSS to PSS.
- **GPU** is device-wide busy time divided by total time from the Adreno KGSL counter. The device reported 401 MHz in the comparison runs. Small changes can reflect noise and emulator activity.
- **Frame rate** counts unique completed presentations from SurfaceFlinger. A static map can show zero new presentations and remain visible. The game ran at about 59.7 presentations per second with a 95th-percentile frame interval of about 16.75 ms.

## Live checks

**Final area view.** After the World and route checks, two consecutive stationary windows measured 79.16% and 79.57% combined CPU, 29.14% and 29.07% device GPU, and 59.69 and 59.68 game presentations per second. Neither window needed a lower-screen redraw. Atlas PSS went from 94.8 to 59.5 MiB as memory settled.

| Process | CPU in the last 26.3 seconds | RAM at the end |
| --- | ---: | ---: |
| Eden with the game patch | 77.44% | 4,623.74 MiB |
| Atlas app | 0.38% | 59.51 MiB |
| Relay, child processes and journal reader | 1.75% | 22.56 MiB |
| Combined | 79.57% | 4,705.81 MiB |

**Matching view checks.** The following figures compare the same sequence before and after the update.

| Live view | Atlas CPU, old → new | Atlas RAM, old → new | Combined CPU, new | Combined RAM, new | Device GPU, old → new |
| --- | ---: | ---: | ---: | ---: | ---: |
| World at rest | 1.71% → 0.38% | 123.7 → 116.2 MiB | 79.45% | 4,770.5 MiB | 30.06% → 29.10% |
| Panning World | 8.66% → 7.73% | 91.1 → 83.8 MiB | 87.51% | 4,739.7 MiB | 31.97% → 31.00% |
| Knight page | 1.78% → 0.38% | 90.7 → 84.8 MiB | 79.95% | 4,745.6 MiB | 30.04% → 29.16% |
| Area after Journal | 2.66% → 1.33% | 64.5 → 57.2 MiB | 79.60% | 4,718.7 MiB | 30.02% → 29.12% |

Each pass opened World for a 16-second reading, panned in both directions with 16 swipes of 650 ms over about 17 seconds, returned to the current area, opened Knight for 16 seconds, then returned to the area for 21 seconds. World and Knight rendered identical screenshots across versions. The cropped area and route screenshots showed color differences of at most 2 out of 255 per channel. Panning averaged 35.32 then 35.43 lower-screen presentations per second including gaps.

**Comparison limits.** The app-closed reference still had the game patch, relay and journal reader. It measured 77.43% CPU, 4,579.1 MiB and 30.16% device GPU at 59.70 fps. The app used less RAM on the matching views. Total memory rose after the relay interruption and map recovery. Eden's graphics allocation grew from 506 to 570 MiB. The relay temporarily reached about 28 MiB before falling back to 12 MiB. The two totals include these effects.

An intermediate pass with the new APK and original relay kept Eden's graphics at 506 MiB. On return from Journal, combined CPU fell from 81.31% to 79.78% and combined RAM from 4,642.8 to 4,636.2 MiB. Device GPU read 30.02% then 30.00%. During panning it read 31.97% then 32.17%. These short runs show little consistent GPU change outside the movement and fade tests.

## Recorded walk on the Thor

The same 30 Hz Crystal Peak position recording fed each APK through its usual socket while Eden continued running. The relay was suspended during both replays. The display showed an active Shade guide in Mines_13. Sample windows covered about 7.4 seconds of movement and 15.8 seconds of fading. These are repeatable rendering checks, separate from actual gameplay.

| Workload | Atlas CPU, old → new | Atlas RAM, old → new | Device GPU, old → new | Lower presentations/s, old → new |
| --- | ---: | ---: | ---: | ---: |
| Moving | 14.13% → 8.68% | 96.2 → 89.5 MiB | 32.33% → 31.21% | 59.78 → 29.16 |
| Stopped, dots fading | 11.78% → 3.74% | 65.5 → 57.0 MiB | 32.91% → 30.75% | 59.72 → 14.94 |

New positions and touches can trigger a draw immediately. The previous version also drew between arrivals for up to 18 seconds. Visible dots now fade on a 60 ms timer while still. The 18-second lifetime, 128 recent dots and 30 Hz source are unchanged. A replay pause of 1.85 seconds dimmed the guide. The same frame restored it.

The relay lost its cached maps on a reconnect during the test. The 0.7.1 [recovery option](../agent-setup.md#check-the-atlas) restored all 11 matching images from the current Eden log. The live layout returned to 26 room entries and 10 crossings. The save check confirmed 2.78 MiB of compressed maps.

## Desktop checks

- The 11 recorded captures retained every source pixel through [area sampling](../src/dev/hkmap/companion/AreaImage.java#L63). Removing transparent borders cut the mean decoded backing image from 7.91 to 3.68 MiB. The app keeps two recent decoded images and up to 14 compressed areas. [World](../src/dev/hkmap/companion/WorldAtlas.java#L71) retains its own cropped tiles while open.
- [World cleanup](../src/dev/hkmap/companion/AtlasInk.java#L23) used 8.28 MiB of scratch arrays on these images, down from 18 MiB. The run queue can grow on other inputs. In 11 alternating Java 17 passes, median cleanup time across the captures fell from 58.55 to 14.88 ms, excluding decoding.
- Java 17 loopback checks with 32,768 samples per batch measured about 4,368 bytes allocated per packet before the change. The [decoder](../src/dev/hkmap/companion/MapSession.java#L77) and reader used under one byte per identical packet and 584 bytes per moving packet after warmup. [Go heartbeat encoding](../tools/live/relay_test.go#L337) dropped from 11 allocations to zero on a repeated snapshot. The relay still transmits every update.

## Repeat the measurement

Open the desired view and let the app settle. For a stationary check, wait at least 20 seconds after movement. Keep the location, power mode, displays and workload consistent across runs. Capture several windows for a more precise comparison. Set `SERIAL` as in [device setup](../agent-setup.md).

```sh
python3 tools/profile-thor.py --seconds 30
python3 tests/test_profile_thor.py
go test -bench=Heartbeat -benchmem tools/live/relay.go tools/live/relay_test.go
```

Choose a different installed Eden with `--eden-package PACKAGE`. Missing Adreno counters or `--no-gpu` leave both GPU readings as `null`. CPU, RAM and presentation checks still require Android shell access to the relevant counters.

The [profiler](../tools/profile-thor.py#L121) samples about once per second using ADB. The actual interval includes shell and SurfaceFlinger overhead. It captures counters only. It does not change settings or control either screen. For the other app ID, add `--package dev.hkmap.companion`. Keep the game running with both displays awake. Compare the same view after a similar warmup. No combat, battery-life or long-duration thermal conclusions were tested.
