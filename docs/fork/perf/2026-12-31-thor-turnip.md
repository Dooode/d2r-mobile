# Turnip on the Thor: the same picture in camp, for less work, 2026-12-31

**Question:** does a Turnip driver draw this game correctly on the Adreno 740, and is it faster than Qualcomm's ([plan](../plans/drivers.md))?

**Answer: yes to both.** Measured in camp only. The owner then played with it, a fight and a dungeon included: "All looks right". Other acts have not been looked at.

| Mean per frame | Turnip | Thor's own | Difference | Error |
|---|---|---|---|---|
| GPU | 12.40 ms | 13.32 ms | **−0.92 ms (7%)** | 0.03 |
| Main thread, CPU | 9.05 ms | 10.74 ms | **−1.68 ms (16%)** | 0.05 |
| of it submit | 5.52 ms | 6.88 ms | −1.36 ms (20%) | 0.06 |
| of it present | 0.46 ms | 0.92 ms | −0.47 ms | 0.01 |
| Frame rate | 60.0 | 60.0 | 0, at the cap | |
| Late frames in 60 s | 3 and 6 | 5 and 3 | too few to tell | |

At the cap this is no higher frame rate but spare time: for heavy fights, a higher 3D scale, or less heat. None of the three has been measured.

**Picture:** screenshots of the same spot match: grass, torches, embers, shadows, rain, the character and the bars. No black blocks, no white squares. None of the workarounds for Qualcomm's driver was on. No graphics errors in the log, no crash in four starts.

**In real play**, from the log of the owner's session with Turnip, about 23 minutes of menus, camp, fights and a dungeon with the player's own settings. No comparison: there is no such session with the own driver.

| One-second means | Median | Worst 5% | Worst |
|---|---|---|---|
| Frame rate | 60.0 | 59.8 | 46.7 |
| GPU per frame | 12.4 ms | 14.5 ms | 20.4 ms |
| Submit, CPU per frame | 6.3 ms | 7.9 ms | 9.2 ms |
| Draws | 945 | 2527 | 3165 |

In the 238 seconds with more than 1500 draws the median was 60.0 fps and 13.1 ms.

**First start:** Turnip built 437 pipelines in 8.8 s. From the second on it takes 0.5 s, like the own driver.

**How:** AYN Thor Max, game 1.0.35, commit cabb05b, camp at the place where the character appears, 1094 draws, 54 passes, 3D scale fixed at 0.75, cap 60, charging, fan on. Four recordings of 60 s with `scripts/bench.sh auto`, in the order Turnip, own, own, Turnip. The error comes from how far two runs with the same driver lie apart.

**Driver:** `Turnip_v26.0.0_R8.zip` from [K11MCH1/AdrenoToolsDrivers](https://github.com/K11MCH1/AdrenoToolsDrivers/releases/tag/v26.0.0-rc08), Mesa 26.0.0-devel (git-5ac41be677), SHA-256 `e634db0f929e2205e95511c769071817d0390180ec72c8e690bc76375e813715`. The own one is 0x802a4035.

**Heat:** 61, 64, 67 and 65 °C on average, 72 °C at most while recording. The runs started at different temperatures, so this says nothing about which driver runs cooler. The guard stopped a fourth run at 82 °C while it loaded, right after three others; it doesn't count and was repeated after a pause of two minutes.
