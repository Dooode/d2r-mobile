// Translate shaders on several threads, see dmsh_shaders.cpp. From D2R-Rakanishu 1.1.0 (https://github.com/N1v0k/D2R-Rakanishu, MIT, N1v0k), comments added.
#pragma once
#include <cstddef>
#include <cstdint>

#define DMSH_API extern "C" __attribute__((visibility("default")))

enum { DMSH_OK = 0, DMSH_TRANSLATE = 1, DMSH_REWRITE = 2, DMSH_TRIM = 3, DMSH_CAPS = 4, DMSH_VALIDATE = 5, DMSH_INPUT = 6 };

struct dmsh_result {
  int64_t tag;      // the number given to dmsh_pool_submit
  int32_t status;   // DMSH_OK, or the step that failed; then only err is set
  uint8_t *spv;
  size_t spv_len;
  char *res;        // the translator's description of the resources, JSON
  size_t res_len;
  char *err;
};
struct dmsh_pool;

// xlate_path: the translator library. Null and a message in err when it can't be loaded
DMSH_API dmsh_pool *dmsh_pool_open(const char *xlate_path, int workers, char *err, size_t err_len);
// stage: vs 0, hs 1, ds 2, gs 3, ps 4, cs 5. json: the job as Program.cs describes it. Both buffers are copied. 0 = accepted
DMSH_API int dmsh_pool_submit(dmsh_pool *p, int64_t tag, int stage, const char *json, size_t json_len, const uint8_t *code, size_t code_len);
// Waits for a result, in any order. 1 = r is filled, 0 = nothing left to wait for, -1 = closed
DMSH_API int dmsh_pool_next(dmsh_pool *p, dmsh_result *r);
DMSH_API void dmsh_result_free(dmsh_result *r);
DMSH_API void dmsh_pool_close(dmsh_pool *p);
// Everything after the translation for one shader, for tests. The result goes back to dmsh_free
DMSH_API int dmsh_post(const uint8_t *in, size_t len, int stage, uint8_t **out, size_t *out_len, char **err);
DMSH_API void dmsh_free(void *p);
