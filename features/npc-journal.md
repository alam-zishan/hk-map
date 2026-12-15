# NPC journal

[NpcJournal.npcs](../src/dev/hkmap/companion/NpcJournal.java#L200) orders 39 entries by known people, unlocked services and unconfirmed encounters. [Person.entry](../src/dev/hkmap/companion/NpcJournal.java#L47) uses the first supported milestone in each row. A meeting or conversation shows **Met**. A rescue, gift, lesson or exchange shows the recorded milestone. The notes describe roles and familiar locations. They do not track movement. The catalog omits later outcomes and boss identities tied to future fights.

With [Hints](../src/dev/hkmap/companion/NpcJournal.java#L204) on, strangers appear first with a name and a clue. The app leaves portraits hidden and excludes anonymous services and hints from the confirmed count. On the Thor the count stayed at 20/39. Leaving the page resets Hints.

With hints off, an open map shop or general store can show **Open** with the keeper's name hidden. All other unconfirmed rows share the same name, description and group. Room visits, rescued grubs, open stations and tents alone cannot identify a character. An unconfirmed entry may represent an interaction the save does not record. The list includes both game modes, so a single save cannot reveal everyone.

## Evidence and sources

[The catalog](../src/dev/hkmap/companion/NpcJournal.java#L62) contains original notes based on the [Hollow Knight Wiki NPC directory and linked biographies](https://hollowknight.wiki/w/NPCs_%28Hollow_Knight%29). The [English dialogue key index](https://hollowknight.wiki/w/Module%3ATabbedDialogue/Hollow_Knight/en.json) helps identify aliases such as Miner for Myla, Giraffe for Willoh, Xun for the Grey Mourner and Big Caterpillar for Bardoon. These references are for maintenance. The catalog works offline.

- The Save Completion Analyzer identifies [Sheo's Great Slash as `hasDashSlash` and Oro's Dash Slash as `hasUpwardSlash`](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L557-L575). The [Grey Mourner's request](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L1310-L1314) and [reward](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L1584-L1588) have separate flags.
- [Signal.read](../src/dev/hkmap/companion/NpcJournal.java#L15) validates integer ranges. [Grubfather](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L1074-L1086) needs an awarded reward, [Nailsmith](https://hollowknight.wiki/w/Nailsmith) refinements run from one to four and [Mister Mushroom](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L1625-L1668) stages two through eight represent one through seven talks.
- [Snail Shaman](https://hollowknight.wiki/w/Snail_Shaman) requires a spell conversation or `fireballLevel` of one. [Shade Soul can bypass Vengeful Spirit](https://hollowknight.wiki/w/Shade_Soul#Trivia), so level two alone can hide a previous encounter. Tiso likewise needs his shield conversation. The journal keeps no separate history.

## Checks

- **Local sample.** [NpcJournal.fields](../src/dev/hkmap/companion/NpcJournal.java#L192) requests 68 booleans and four integers. All keys and types matched one Switch 1.3.2.9 sample. This does not establish when the game writes each flag.
- **Automated.** [NpcJournalTest](../tests/NpcJournalTest.java#L10) exercises each key in isolation, anonymity, ordering, milestone priority and invalid counts using synthetic data.
- **Device check still needed.** Compare the shop before and after meeting its keeper, then check a lesson or reward after saving.
