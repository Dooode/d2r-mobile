// The game's videos (hle_movie.c)
#pragma once
int dm_movie_on(void);   // a cutscene is playing: 1 from its start to its end or skip. Videos that repeat (credits, title) don't count. Any thread. Always 0 in a build without a decoder
