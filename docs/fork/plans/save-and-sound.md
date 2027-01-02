# Save when the app is left, and sound after coming back

**Why first:** these are faults in the app as it is today, not new features. They were found on 2026-12-30 while comparing with [D2R-Rakanishu](../RAKANISHU.md), and upstream has them too. None needs a new pack.

**State on 2026-12-30:** all four are fixed on branch `android/save-and-sound`, based on `android/pr-349`. `scripts/check.sh --apk` passes with nothing skipped. Found by reading the code. **On the Thor, 2026-12-30, 14:04:** Home during a game saved the character in 0.26 and 0.32 s. In the main menu after a game the first version waited 5 seconds; corrected in f45c130, that one case is still to be repeated. Sound after a lost output, direction pad and the log's size are not tested on a device yet. The guard saw 80 °C for a moment both times the game was left or reopened, with the fan at full speed, and paused it.

| Fault | Cause | What the player sees |
|---|---|---|
| **Leaving the app doesn't save** | The iOS and Mac versions ask the game to save before they go to the background (`dm_save_wait`). Nothing in `dm/android` does. The game itself saves every 5 minutes and not when it is left | If Android closes the app in the background, up to 5 minutes of play are gone |
| **Sound can stay off** | When a lost audio stream can't be opened again, for example after Bluetooth disconnects, the app switches to a silent output. `dm_audio_suspend` skips such a stream on return, so nobody tries again (`dm/host/hle_audio.c`) | No sound until the app is restarted |
| Direction pad after Home | `PadInput.reset()` clears buttons and sticks but not the four direction flags | The first press after coming back can be lost |
| `boot.log` never gets smaller | It is only ever appended to (`dm/android/jni_android.c`) | Storage fills slowly |

## What was built

- **Save on leaving.** `onPause` already posts to the lifecycle thread. That thread now asks for the save (`dm_save_wait`, 2.5 s at most) before it suspends graphics and sound, once per leave, and once more at `onStop` if the first try failed. Not outside a game. If the player is back before the save is done, nothing is suspended. As on iOS, there is no special case for a dead character.
- **Why frames are dropped meanwhile.** Without a window, showing a frame waits for one, and the game's ticks run on the same thread. The save would wait with it. So while saving, a frame without a window is dropped (`dm_android_vk_drop_without_window`).
- **Sound.** A lost output is opened again up to 20 times, one second apart, with the silent output running in between. Coming back to the app, or the game starting the stream, tries again. Exclusive mode from upstream pull request 344 stays. The test uses the simulated sound output from D2R-Rakanishu; on the code before the change it shows the sound staying off.
- **Direction pad:** `PadInput.reset()` clears the four flags. No automatic test.
- **Log:** `log_trim.h` cuts `boot.log` in place instead of starting a second file, because the log sharing looks for the previous run in the same file.

## Left to do

1. The device tests below, in D2R Dev with test characters. In `boot.log`, look for `lifecycle: player left, save done` and `audio: lost output is back`.
2. **Save every 60 seconds** as an option to test: a timer calling `dm_request_save()`. Rakanishu changes the game's own interval instead, which needs a new pack. Only if a save causes no late frame.

## Device tests

- Home, recent apps, screen off, a call: a save commit appears in `boot.log` each time, and the world hasn't moved on.
- With the pause menu open, in town, in a fight, while dying, on a loading screen, with an item in the hand.
- End the process right after Home, ten times: the last item picked up is still there, and nothing is doubled.
- Bluetooth off during play and in the background; headphones in and out; sound returns each time.
- `perf-bench`: no additional late frames.
