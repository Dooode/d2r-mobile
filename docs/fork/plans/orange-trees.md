# Orange and yellow trees

**Reported by the owner:** some trees, and some objects on the ground, look orange or yellow.

**State:** no root cause, and possibly no fault. In all 367 upstream issues and pull requests nobody reports it, so there is no fix to take.

**Most likely it is the game's own autumn art.** Upstream screenshots from a Mac and an iPhone 17 Pro (issue 144) show yellow-brown trees and mixed green and orange ivy at the same camp. Those devices use another graphics system. This is not proof for the trees the owner means.

## First: is it a fault?

1. Screenshot of the tree and of a ground object, on both devices. Note the area and the time of day in the game.
2. The same spot on a PC or a Switch. **If it looks the same, stop here** and note it in this file. (The port has no legacy graphics to compare with.)
3. Look closely: single orange leaves among green ones are art. One flat tint over the whole object, straight edges or flickering are a fault.
4. Custom tab, dark area brightness to Original, same spot. Our brightening multiplies light up to 4 times and can exaggerate a warm tint.
5. Leave the area and come back. If the color changes, suspect the texture handling below.

## If it is a fault

The two devices run with opposite settings for three of our shader workarounds. A tree that is orange on **both** can't be explained by one of those alone.

Each test is one marker file in `files/dm/` of D2R Dev and a restart. One at a time, screenshot each time:

| Suspect | Test | It is this if |
|---|---|---|
| A texture that is stale or decoded wrongly | `gfx-native-bc` = 0 | the color or pattern changes. The log then may say `texture changed by CPU after GPU write` |
| Our shader rewrites | `gfx-nan-minmax`, `gfx-ldc-fold`, `gfx-forward-temps` = 0 | the tree turns green |
| Corrupt light lists, Thor | `gfx-dispatch-guard` = 1 | orange tiles with straight edges disappear. Upstream issue 256 had such a case |
| Ground objects, Thor | add `c:fc85981c8d9148c9` to `gfx-pipe-skip` (back it up first) | the orange objects change or vanish |
| Duo only | `gfx-quad-derivatives` = 0, then `gfx-warp32` = 0 | the tree turns green |

**Never set `gfx-warp32` = 1 on the Thor.** The GPU stopped responding on that model (upstream issue 141).

Still open after that: replace the foliage shader (`38f344adf801b153`, `9cd7c74d6b3a8ea3`) with plain magenta through `files/dm/spv-override/`. If the tree turns magenta, the fault is in or before that shader.

Save `boot.log` and the screenshots with every step. A fix is turned on per GPU model and driver in `xbg_adreno_policy.h`, never for a whole family, and needs before and after pictures from both devices.
