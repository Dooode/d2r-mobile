# Remove Russian

**Wanted by the owner, 2026-12-30:** no Russian in any language switcher, and none in the compiled game files.

**Verdict:** possible, in one step with the next pack. Five languages stay: English, Chinese, Spanish, Korean, Portuguese.

**State, 2026-12-30:** built on branch `android/classic` (ffc5f47). `scripts/no_russian.py` finds none in the app and in a full pack. In the running game on a Mac: five languages in the row, a saved Russian and a device set to Russian both start in English. Not on a device yet.

## Where Russian is today

Looked up in the source of test build 15f402c, and measured in the newest pack for game 1.0.35.

| Place | What is there | After |
|---|---|---|
| Custom tab, Text Language. **The only language switcher:** the game's own rows on the sound page are already taken out | value 3, "Русский" | gone, the arrows go from Español to 한국어 |
| Voice Language, only in builds with cutscenes | Chinese and English | no change |
| First start on a device set to Russian | the game starts in Russian (`dm_lang_from_tag`) | it starts in English |
| App: texts of the launch screens, `values-ru` | 109 texts | not generated |
| App: `dm_i18n_tab.h`, compiled into `libdm.so` | one Russian column | no column |
| Pack: `ui.json` in `overlay/` | 2,673 entries with a Russian text | English in that column |
| Pack: six text files in `overlay_variants/item_notes/` | 5,172 entries | English in that column |
| Pack: `touch_strings.tsv` | 18 lines | not generated |
| Pack: letters for "Ур.", "Жизнь" and "Мана" in `hud_v4_ui/` | a few small pictures | not generated: they come from the table |
| Pack: the game program in `out/` | nothing | – |
| `data/`: `16-00000001.data` and `16-00000002.data` | Russian voices, 232 MB | not needed, see below |

**English in the column instead of no column:** the game's text files have 13 languages per entry, and nobody knows what the game does when one is missing. The languages without a translation of ours get English the same way.

## The player's own archives

The app never changes or deletes files in `data/`. So:

- **Voices:** archives 06 to 16 hold the voices of 11 languages. They aren't among the 18 the app checks, and upstream's iOS package leaves them out. The guide will say that `16-*` need not be copied, and may be deleted. Test this once on the Thor before the guide says so.
- **Texts:** the original text files inside the archives have all 13 languages in the same files. They stay, and nothing can select Russian any more. Removing them would mean replacing every text file of the game in the pack, without any effect a player could see.

## What stays

- **Cyrillic in character names,** typed or imported. It belongs to the player's saves, not to a language setting. The keyboard rule for `ru` in `TextInputRules` stays for the same reason.
- **The Russian column in `ui_text.tsv` and `android_text.tsv`.** The generators skip it. Deleting it changes all 542 lines, and then every upstream pull request that adds a text conflicts. Delete it once those we want are in. New texts of ours no longer need Russian.
- `DM_LG_RU` in the header, because the iOS code names it.

## Steps

1. **Host, no pack needed:** `dm_lang_from_tag("ru")` gives English. A saved `lang=3` counts as 1, English. A `Settings.json` with `Language` or `VoiceLanguage` 7 is set to 0, also when the player never touched the switch, because a first start on a Russian device wrote it by itself.
2. **Keep the numbers.** Korean stays 4 and Portuguese 5: both are saved in players' settings files. The row steps over 3.
3. **Generators:** `dm_i18n.py` (header, English for `ruRU`, Russian cell may be empty), `touch_strings.py`, `annot_strings.py` for the item notes, `gen_strings.py`, `gen_hud_v4.py`. In `touch_layout.py` the row gets five values.
4. **Any other text file the pack replaces** gets English in `ruRU` at the end of `gen_romfs_overlay.py`, so that a later script can't bring Russian back.
5. **Pack:** goes into the [one further pack](../ROADMAP.md#one-more-pack-not-four). Steps 3 and 4 change the pack's code, so they wait for it. Step 1 can go earlier.
6. **Texts:** README in three languages, `docs/MAC.md`, `dm/i18n/README.md`, the custom tab plan, the GitHub page: five languages instead of six.

## Tests

- `t_i18n.c`, `t_fs.c`: device languages `ru`, `ru-RU`, `ru-UA` give English. Saved 3 becomes English, saved 4 and 5 stay Korean and Portuguese. `Language` 7 becomes 0, and so does the voice.
- `test_touch_layout_language.py`: five names, none of them Russian.
- **New part of `check.sh`, `no_russian`:** no Cyrillic in the generated header, in `libdm.so` or in the app's texts, and no `ru` among the languages of the APK.
- **New check at the end of the pack build:** every text file in the pack is unpacked, and its Russian column equals the English one.
- Thor: Android set to Russian, first start of D2R Dev with fresh settings. A settings file with `lang=3`. A character with a Cyrillic name is listed and loads. Start and play without the two `16-*` archives.
