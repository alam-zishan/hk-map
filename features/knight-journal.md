# Knight journal

The four pages read a single saved `playerData` snapshot. Health, Soul and Geo can change during play before the next save. The model uses numbers and booleans only. [KnightJournal.collectFields](../src/dev/hkmap/companion/KnightJournal.java#L371) collects the keys by visiting each page once with an empty snapshot. Read all variant fields before branching on their values. [KnightJournalTest.fields](../tests/KnightJournalTest.java#L138) checks this with several inputs.

## Reading the pages

- [Profile](../src/dev/hkmap/companion/KnightJournal.java#L79) uses [the saved completion percentage](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/HKCheckCompletion.js#L417-L432) and [the mode code](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/HKCheckCompletion.js#L710-L719). The game can store zero health. Missing and invalid counters show **Unknown**.
- [Grubs and rewards](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L1073-L1091) use separate counters with a limit of 46. Subtract rewards already offered from grubs rescued to find how many are waiting. This cannot tell whether the player picked up each reward. The [three Dreamer flags](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L895-L909) identify each seal. Herrah uses `hegemolDefeated`. Only three known flags can substitute for a missing seal total.
- [Abilities](../src/dev/hkmap/companion/KnightJournal.java#L146) use [ownership flags and spell levels](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L474-L622). A dash can be temporarily unavailable while the Knight owns its cloak. Level two records both the earlier spell and its replacement. [Focus](https://hollowknight.wiki/w/Focus) is innate. [Great Slash and Dash Slash](https://github.com/ShootMe/LiveSplit.HollowKnight/blob/41b6cc67dff7bff138e15e54debaeb801267521a/HollowKnightComponent.cs#L435-L436) use `hasDashSlash` and `hasUpwardSlash`, respectively.
- [Inventory](../src/dev/hkmap/companion/KnightJournal.java#L190) separates [spent keys](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/HKCheckCompletion.js#L1414-L1424) from held items. The [City Crest](https://hollowknight.wiki/w/City_Crest) is consumed at the city gate. The [flower reward](https://github.com/ShootMe/LiveSplit.HollowKnight/blob/41b6cc67dff7bff138e15e54debaeb801267521a/HollowKnightComponent.cs#L1049-L1051) confirms delivery. Accepting the flower alone cannot confirm it. Relic counts show stock and the details show [sales and values](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L6038-L6061). [Pin and marker fields](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L3827-L3901) describe ownership only.
- [Charms](../src/dev/hkmap/companion/KnightJournal.java#L300) use [40 numbered save slots](https://hk-modding.github.io/api/articles/charms.html). Each slot has separate ownership, equipment and cost fields. The Switch sample and [LiveSplit](https://github.com/ShootMe/LiveSplit.HollowKnight/blob/41b6cc67dff7bff138e15e54debaeb801267521a/HollowKnightComponent.cs#L524-L535) use `fragileHealth_unbreakable` for Heart. [Grimmchild and Carefree Melody](https://github.com/ShootMe/LiveSplit.HollowKnight/blob/41b6cc67dff7bff138e15e54debaeb801267521a/HollowKnightComponent.cs#L504-L509) share slot 40. [Kingsoul and Void Heart](https://github.com/ShootMe/LiveSplit.HollowKnight/blob/41b6cc67dff7bff138e15e54debaeb801267521a/HollowKnightComponent.cs#L530-L535) share slot 36. Alternate forms never add a slot.

## Verification

**Local check.** One Switch 1.3.2.9 snapshot supplied all 221 fields and produced 119 rows. This checks the field names and types on one save. It does not verify every quest transition or alternate form on hardware.

**Automated tests.** [KnightJournalTest.main](../tests/KnightJournalTest.java#L13) passed with Java 17 and the shared `JournalEntry` record contract. From the integrated checkout, run the following commands.

```sh
javac --release 17 -d build/tests src/dev/hkmap/companion/JournalEntry.java \
    src/dev/hkmap/companion/KnightJournal.java tests/KnightJournalTest.java
java -cp build/tests dev.hkmap.companion.KnightJournalTest
```

**Device checks still open.** Compare the pages with the game after a bench save, key use, a spell upgrade, a grub rescue and a charm change. Recheck after switching profiles.
