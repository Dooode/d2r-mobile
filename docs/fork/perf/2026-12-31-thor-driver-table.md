# The table for graphics drivers costs nothing on the Thor, 2026-12-31

**Question:** since `android/drivers`, every Vulkan call jumps through a table, so that another driver can be put behind it ([plan](../plans/drivers.md), step 3). Does that cost frame time?

**Answer: no.** The difference is smaller than what a player or a thermometer could notice, and it points the other way.

| Mean per frame | With table | Direct calls | Difference | Error |
|---|---|---|---|---|
| Submit, CPU | 6.840 ms | 6.896 ms | −0.056 ms | 0.027 |
| Main thread, CPU | 10.755 ms | 10.747 ms | +0.008 ms | 0.023 |
| Present, CPU | 0.905 ms | 0.920 ms | −0.015 ms | 0.011 |
| GPU | 13.321 ms | 13.317 ms | +0.003 ms | 0.017 |
| Frame rate | 60.0 | 60.0 | 0 | |
| Late frames in 60 s | 5 and 3 | 6 and 6 | too few to tell | |

**How:** AYN Thor Max (Adreno 740, driver 0x802a4035), game 1.0.35, camp at the place where the character appears, 1094 draws, 3D scale fixed at 0.75, cap 60, charging, fan on. Two builds of 8c16556 that differ in `libdm.so` only: one imports 117 Vulkan functions from the system, the other none. Four recordings of 60 s with `scripts/bench.sh auto`, in the order table, direct, direct, table, so that warming up counts for both. The error comes from how far two runs of the same build lie apart.

**Heat:** 52, 58, 62 and 65 °C on average, in the order of the runs, 71 °C at most while loading. The guard never stopped the game.

The submit gain of 0.06 ms is about twice its error. Don't count on it: two runs per build are few.

**Still to measure:** the same on the Duo.
