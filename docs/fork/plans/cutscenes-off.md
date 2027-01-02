# Leaving out the cutscenes

**Question:** can the app give back the space the films take, without a new pack and without harm to anything else?

**Yes, about 1.2 of 5.2 GB.** The check page of a game folder has a row "Cutscenes" with the button Leave Out, and Customize has it too. It works before Build Game Files and for a folder that is ready to play. After a question it takes a few seconds.

**It is one way.** The films are deleted from the player's own archives. To get them back, the player copies `00-00000002.data` and `00-00000003.data` again (or the whole data folder); the app then finds the films by itself. That is why cutscenes stay in unless the player decides otherwise.

## How it works

- The game reads its archives where the player put them, and the import pack contains no films. So only the archives can become smaller.
- `Films.java` writes an archive again and leaves gaps where the films were. **A gap takes no space and reads as zeros, and the archive keeps its size.** Everything else stays in its place, so the game, the check of the folder and the pack build work as before.
- The new archive is complete before it takes the place of the old one. When the app ends in the middle, the old one is still there and the half-written one is deleted at the next start. For that moment it needs 0.6 GB of free space.
- Before anything is deleted, each film is recognized by the MD5 of its header. Something else in that place stops the work, and nothing changes.
- There is no setting: the app looks whether the films are there. The game finds zeros instead of a film, writes one log line and goes on after 0.3 seconds.

## What goes and what stays

| | Films | Size |
|---|---|---|
| Goes | the opening, acts 2 to 5, the ends of acts 4 and 5 | 1.24 GB |
| Goes, only if the player copied all archives | the same opening in Chinese and Japanese, act 5 in Japanese | 0.83 GB |
| Stays | two logos, the pictures behind the title and the credits | 0.1 GB |

The places are the same in 1.0.34 and 1.0.35.

## SD cards

**Cards with FAT or exFAT can't do it,** because these formats store the zeros (seen with a FAT card in the emulator). The app tries it with a small file first, says so, and changes nothing. The engine could read a really shortened archive with a list of what is missing (`.holes`, from upstream), but the scripts of the pack build can't. They are part of the pack's fingerprint, so changing them needs a new pack.
