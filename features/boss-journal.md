# Boss journal evidence

This page names late fights. In Atlas, each [hidden row](../src/dev/hkmap/companion/BossJournal.java#L14) has the same name, value, description and group. [BossJournal.bosses](../src/dev/hkmap/companion/BossJournal.java#L215) rebuilds the list from the current save. The model keeps no prior reveals.

## Coverage

The [roster](../src/dev/hkmap/companion/BossJournal.java#L54) covers [47 fights and variants](https://hollowknight.wiki/w/Bosses_%28Hollow_Knight%29), including Zote’s arena duel. The Hunter and Tiso have no fight. Repeated encounters with the same boss share one entry. Locations describe where the fight appears in the game. A victory can come from another arena.

Switch 1.3.2.9 predates [Godmaster 1.4.2.4](https://hollowknight.wiki/w/Godmaster). Forty fights are available on that patch. The [Switch roster](../src/dev/hkmap/companion/BossJournal.java#L220) leaves the other seven out of the list and progress count. They are Brothers Oro & Mato, Paintmaster Sheo, Great Nailsage Sly, Pure Vessel, Sisters of Battle, Winged Nosk and Absolute Radiance.

## Info mode

By default every unconfirmed entry has the same closed-eye symbol and `???` label. **Info mode** moves unconfirmed entries to the top and offers a [short clue](../src/dev/hkmap/companion/BossJournal.java#L283) for each name. Portraits stay hidden. Leaving Bosses resets the toggle. [Tests](../tests/BossJournalTest.java#L155) check every clue and confirm the same results in both modes.

## Reading a save

[fields()](../src/dev/hkmap/companion/BossJournal.java#L202) lists the playerData keys. Dots mark nested fields. The [decision code](../src/dev/hkmap/companion/BossJournal.java#L251) accepts lowercase `true` for a flag. Missing, false or malformed evidence alone leaves a row hidden. A confirmed win takes priority over an encounter.

| Evidence | Result and source |
| --- | --- |
| Defeat flags | A boss-specific victory or a saved kill in the Hunter’s Journal gives **Defeated**. See [LiveSplit’s boss mappings](https://github.com/ShootMe/LiveSplit.HollowKnight/blob/41b6cc67dff7bff138e15e54debaeb801267521a/HollowKnightComponent.cs#L542-L602) and [Save Analyzer’s location list](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L185-L264). The two Hornet fights and two Crystal Guardians require distinct flags. The shared species entry cannot distinguish them. |
| Fight events | **Fought** records an encounter with no confirmed win. Examples include [activating Soul Master or Uumuu](https://github.com/ShootMe/LiveSplit.HollowKnight/blob/41b6cc67dff7bff138e15e54debaeb801267521a/HollowKnightSplitSettings.cs#L373-L392), [breaking the chains](https://hollowknight.wiki/w/The_Hollow_Knight#Behaviour_and_Tactics) and [opening False Knight’s escape route](https://hollowknight.wiki/w/False_Knight#Behaviour_and_Tactics). `foughtGrimm` and the dedicated Broken Vessel, Flukemarm and Massive Moss Charger encounter flags are [present in 1.3](https://github.com/ShootMe/LiveSplit.HollowKnight/blob/41b6cc67dff7bff138e15e54debaeb801267521a/PlayerData/V1315.txt#L1262-L1369). Their exact trigger points still need live checks. |
| Groups | One [Oblobble](https://hollowknight.wiki/w/Oblobbles) can fall while its partner survives. `killedOblobble` gives **Fought**. Completing the silver trial confirms the pair. The gold trial ends with [God Tamer](https://hollowknight.wiki/w/God_Tamer). [Watcher Knights](https://hollowknight.wiki/w/Watcher_Knight#Notes) receive their journal entry at the end of the whole fight. |
| Dream battles | [Warrior Dream states](https://github.com/homothetyhk/HollowKnight.ItemChanger/blob/e57bc4e37bf7297f39b51b17af93f80c1ef8ce9e/ItemChanger/Locations/SpecialLocations/DreamWarriorLocation.cs#L22-L29) mean untouched (0), beaten (1) or Essence collected (2). The last two both confirm victory. [Dream boss Essence flags](https://github.com/ShootMe/LiveSplit.HollowKnight/blob/41b6cc67dff7bff138e15e54debaeb801267521a/HollowKnightComponent.cs#L1335-L1350) also confirm the matching dream fight. |
| Win counts | Only [two counters](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L6106-L6119) supply a total. `whiteDefenderDefeats` records up to [5 dream wins](https://hollowknight.wiki/w/White_Defender) and `greyPrinceDefeats` up to [10](https://hollowknight.wiki/w/Grey_Prince_Zote). Neither includes Godhome rematches. Duplicate flags add no wins. |
| Godhome | The [44 statue keys](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L6433-L7663) have three independent [completion tiers](https://hollowknight.wiki/w/Hall_of_Gods). The HollowKnight and Radiance statues represent Pure Vessel and Absolute Radiance. A [completed Pantheon](https://hollowknight.wiki/w/Pantheons) also confirms its final boss, plus Sisters of Battle and Winged Nosk for the fifth. In [Godseeker mode](https://hollowknight.wiki/w/Godseeker_Mode) Atlas uses only completed tiers and Pantheons. |

Room visits, dialogue, grave pins, unlocking a statue, banishment, total play time, deaths and remaining Hunter’s Journal kills cannot reveal a fight. Some encounters leave no reliable flag. Their entries can stay hidden after a loss. The save gives no attempt count, falls, fight times or order of wins. Edited saves can supply misleading flags.

## Checks

- **Automated.** [BossJournalTest](../tests/BossJournalTest.java#L13) uses synthetic maps. Run the Java 17 main class `dev.hkmap.companion.BossJournalTest` with `BossJournal` and `JournalEntry`. Coverage includes [false positives](../tests/BossJournalTest.java#L23), [win counts](../tests/BossJournalTest.java#L72), [variant isolation](../tests/BossJournalTest.java#L101) and [roster size](../tests/BossJournalTest.java#L131).
- **Offline check.** The read-only 1.3.2.9 sample contained 80 of 222 requested keys. It yielded 12 recorded victories, no encounter-only rows and 35 hidden rows across the full catalog. Of those, 28 appear on this Switch version. This checks parsing against one save. It cannot verify every trigger.
- **Device checks still open.** Compare a save before a challenge, after leaving a fight and after winning. Switch profiles to check that previous reveals disappear. Godmaster needs a later game build.
