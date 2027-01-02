# Review guide

Look for these first; they have caused real failures in this project:

1. Lost or damaged saves: anything touching `SaveTransfer`, `hle_fs`, `dm_cloudsync`, or that needs an uninstall.
2. A GPU workaround switched on for more models or drivers than were tested.
3. A Vulkan barrier, load operation or object lifetime made looser without a reason in the change.
4. A changed pipeline key or state, which makes every saved warm-up list useless.
5. Touch: a drag that can end without a drop or cancel. It can drop, buy or sell an item.
6. Game content, keys, personal paths or email addresses in the diff.
7. A speed claim without device numbers.

For each finding, give the file and line, and the input or device state that goes wrong. Skip what `scripts/check.sh` already tests. At most five nits, and none on code that comes unchanged from upstream.
