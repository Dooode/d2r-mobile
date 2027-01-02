// 30 fps while nobody plays (dm_idle.c)
#pragma once
enum { DM_IDLE_TOUCH, DM_IDLE_PAD };
void dm_idle_input(int from, int held);   // any thread, whenever the front end reports input. held: a finger is down, a button is pressed or a stick is out
int dm_idle(void);                        // any thread, every frame: 1 = nobody has played for 5 s, and DM_IDLE_SAVER=1
