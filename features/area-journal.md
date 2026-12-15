# Area journal

[AreaJournal.guides](../src/dev/hkmap/companion/AreaJournal.java#L186) puts the current area first. A matching Quick Map ID reveals its guide and wildlife even before you get the map. After leaving, you need the map to see those notes again. The [picker](../src/dev/hkmap/companion/JournalView.java#L348) hides all remaining areas. World labels open the guide for that root. The current location alone carries the Here tag. A room name, creature flag or earlier visit cannot unlock a guide.

[AreaJournal.fields](../src/dev/hkmap/companion/AreaJournal.java#L149) requests 14 map flags and 48 creature flags. Map ownership can come from a live captured tile or an exact `true` save flag. A wildlife defeat requires a `true` save flag. **Defeated** means the save records a defeat of that species anywhere. **Unconfirmed** means no recorded defeat. Sightings are unknown. [Creature symbols](../src/dev/hkmap/companion/CreatureInk.java#L47) share silhouettes within families. The [Crawlid](https://hollowknight.wiki/w/Crawlid#Trivia) stays informational because its journal entry unlocks automatically. Atlas ignores remaining kill counts. **Bosses** filters the Switch journal by map root and only shows confirmed encounters or victories. **Notes** toggles the area advice. Entries describe possible inhabitants, including nearby subareas. The roster can change as the story advances.

## Sources

The [Switch verifier's AREAS table](../tools/verify-atlas.py#L10) supplies the map flags and root names. The [Save Completion Analyzer database](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L1815-L2522) identifies the creature names behind the save keys. For example, [LaserBug](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L1815) is Crystal Crawler and [CrystalCrawler](https://github.com/ReznoRMichael/hollow-knight-completion-check/blob/849eeccdab7f19a3b4f19a9f7abe4eaeb048d21c/src/js/hk-database.js#L2271) is Glimback.

The [catalog](../src/dev/hkmap/companion/AreaJournal.java#L19) uses original notes. The Hollow Knight Wiki's inhabitant lists and linked creature pages informed the habitat and behavior checks. These are development references. The app reads no external content for this catalog.

| Area | Example behavior |
| --- | --- |
| [Dirtmouth, including King's Pass](https://hollowknight.wiki/w/Dirtmouth#Sub-area:_King's_Pass) | [Lifeseed](https://hollowknight.wiki/w/Lifeseed) |
| [Forgotten Crossroads](https://hollowknight.wiki/w/Forgotten_Crossroads) | [Gruzzer](https://hollowknight.wiki/w/Gruzzer) |
| [Greenpath](https://hollowknight.wiki/w/Greenpath) | [Fool Eater](https://hollowknight.wiki/w/Fool_Eater) |
| [Fog Canyon](https://hollowknight.wiki/w/Fog_Canyon) | [Ooma](https://hollowknight.wiki/w/Ooma) |
| [Fungal Wastes](https://hollowknight.wiki/w/Fungal_Wastes) | [Fungoon](https://hollowknight.wiki/w/Fungoon) |
| [City of Tears](https://hollowknight.wiki/w/City_of_Tears) | [Husk Sentry](https://hollowknight.wiki/w/Husk_Sentry) |
| [Royal Waterways](https://hollowknight.wiki/w/Royal_Waterways) | [Flukemon](https://hollowknight.wiki/w/Flukemon) |
| [Crystal Peak](https://hollowknight.wiki/w/Crystal_Peak) | [Crystal Crawler](https://hollowknight.wiki/w/Crystal_Crawler) |
| [Resting Grounds](https://hollowknight.wiki/w/Resting_Grounds) | [Entombed Husk](https://hollowknight.wiki/w/Entombed_Husk) |
| [Howling Cliffs](https://hollowknight.wiki/w/Howling_Cliffs) | [Tiktik](https://hollowknight.wiki/w/Tiktik) |
| [Deepnest](https://hollowknight.wiki/w/Deepnest) | [Dirtcarver](https://hollowknight.wiki/w/Dirtcarver) |
| [Ancient Basin](https://hollowknight.wiki/w/Ancient_Basin) | [Mawlurk](https://hollowknight.wiki/w/Mawlurk) |
| [Kingdom's Edge](https://hollowknight.wiki/w/Kingdom's_Edge) | [Primal Aspid](https://hollowknight.wiki/w/Primal_Aspid) |
| [Queen's Gardens](https://hollowknight.wiki/w/Queen's_Gardens) | [Spiny Husk](https://hollowknight.wiki/w/Spiny_Husk) |

## Verification

- **Local check.** All 62 requested keys were booleans in one Switch save sample. All 48 tracked names matched the database. This checks the schema and labels only.
- **Automated.** Run [AreaJournalTest](../tests/AreaJournalTest.java#L29) with Java 17. It uses synthetic data for all roots and flags, missing or malformed values, grouping and spoiler checks.
- **Thor 0.7.0.** Tested the Greenpath label in World at two scales, four wildlife icons, three confirmed victories, area notes and returning to the same zoom.
- **Device check still needed.** Enter an unmapped area, leave it and return with a map. Compare the two Crystal Peak creature flags above against separate first defeats after saving.
