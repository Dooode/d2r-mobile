#!/usr/bin/env python3
"""The table for the Vulkan calls (tools/gen_vk_table.py, vk_table.inc):  test_vk_table.py <NDK folder> [folder for the files]

1. On this computer, with two made-up drivers: a call reaches the driver that is set, with all its arguments and its result. A library
   that lacks a function is refused by name and changes nothing.
2. Built for Android: a call through the table is a load and a jump and nothing else, and callers go there directly.
"""
import glob
import os
import pathlib
import re
import subprocess
import sys
import tempfile

HERE = pathlib.Path(__file__).resolve().parent
ANDROID, REPO = HERE.parent, HERE.parents[2]
FAKE = r'''
#include <vulkan/vulkan.h>
#define F __attribute__((visibility("default")))
static uint64_t sum;
F VkResult vkCreateInstance(const VkInstanceCreateInfo *a, const VkAllocationCallbacks *b, VkInstance *c) { (void)a; (void)b; *c = (VkInstance)(uintptr_t)ID; return VK_SUCCESS; }
F VkResult vkQueueSubmit(VkQueue q, uint32_t n, const VkSubmitInfo *s, VkFence f) { (void)q; (void)s; (void)f; return (VkResult)(ID * 1000 + n); }
F void vkCmdPipelineBarrier(VkCommandBuffer c, VkPipelineStageFlags s, VkPipelineStageFlags d, VkDependencyFlags f, uint32_t nm, const VkMemoryBarrier *m, uint32_t nb,
    const VkBufferMemoryBarrier *b, uint32_t ni, const VkImageMemoryBarrier *i) { (void)c; sum = ID * 1000000 + s * 100000 + d * 10000 + f * 1000 + nm * 100 + nb * 10 + ni + !!m + !!b + !!i; }
F void vkCmdSetDepthBias(VkCommandBuffer c, float a, float b, float d) { (void)c; sum = (uint64_t)(ID * 1000 + a * 100 + b * 10 + d); }
#ifdef ALL
F void vkCmdDraw(VkCommandBuffer c, uint32_t v, uint32_t i, uint32_t fv, uint32_t fi) { (void)c; sum = ID * 10000 + v * 1000 + i * 100 + fv * 10 + fi; }
#endif
F uint64_t fake_sum(void) { return sum; }
'''
CALLER = r'''
#include <assert.h>
#include <dlfcn.h>
#include <stdio.h>
#include <string.h>
#include <vulkan/vulkan.h>
#include "vk_table.h"
// not calls: vkDestroyInstance(x) "vkGetMemoryFdKHR(" /* vkCmdDispatch(c) */
static void check(void *lib, uint64_t id) {
    uint64_t (*sum)(void) = (uint64_t (*)(void))dlsym(lib, "fake_sum");
    VkInstance in = 0; assert(vkCreateInstance(NULL, NULL, &in) == VK_SUCCESS && (uintptr_t)in == id);
    assert(vkQueueSubmit(NULL, 7, NULL, VK_NULL_HANDLE) == (VkResult)(id * 1000 + 7));
    VkMemoryBarrier m = {0}; VkBufferMemoryBarrier b = {0}; VkImageMemoryBarrier i = {0};
    vkCmdPipelineBarrier(NULL, 1, 2, 3, 4, &m, 5, &b, 1, &i); assert(sum() == id * 1000000 + 100000 + 20000 + 3000 + 400 + 50 + 1 + 3);
    vkCmdSetDepthBias(NULL, 4, 5, 6); assert(sum() == id * 1000 + 456);
    vkCmdDraw(NULL, 1, 2, 3, 4); assert(sum() == id * 10000 + 1234);
}
int main(int n, char **v) {
    (void)n; char missing[64] = "";
    void *system = dlopen("libvulkan.so", RTLD_NOW), *other = dlopen(v[1], RTLD_NOW), *part = dlopen(v[2], RTLD_NOW); assert(system && other && part);
    check(system, 1);                                                                       // set when the program loads
    assert(dm_vk_table_use(part, missing, sizeof missing) == -1 && !strcmp(missing, "vkCmdDraw")); check(system, 1);
    assert(!dm_vk_table_use(other, missing, sizeof missing)); check(other, 2);
    assert(!dm_vk_table_use(system, NULL, 0)); check(system, 1);
    return 0;
}
'''


def run(*cmd, **kw):
    return subprocess.run([str(c) for c in cmd], check=True, text=True, stdout=subprocess.PIPE, **kw).stdout


def functions(objdump, path):
    """name -> instructions, of an object file or library"""
    out, name = {}, None
    for line in run(objdump, '-d', '--no-show-raw-insn', path).splitlines():
        m = re.match(r'[0-9a-f]+ <([^>]+)>:', line)
        if m:
            name = m.group(1)
            out[name] = []
        elif name and re.match(r'\s*[0-9a-f]+:', line):
            out[name].append(' '.join(line.split(':', 1)[1].split()))
    return out


def main(ndk, folder):
    tools = pathlib.Path(glob.glob(f'{ndk}/toolchains/llvm/prebuilt/*')[0])
    include = tools / 'sysroot/usr/include'
    d = pathlib.Path(folder)
    (d / 'inc').mkdir(exist_ok=True)
    for sub in ('vulkan', 'vk_video'):   # the NDK's Vulkan headers without its C library
        if not (d / 'inc' / sub).exists():
            (d / 'inc' / sub).symlink_to(include / sub)
    flags = ['-O2', '-Wall', '-Werror', '-isystem', d / 'inc', '-I', ANDROID]
    generate = [sys.executable, ANDROID / 'tools/gen_vk_table.py', include / 'vulkan']

    (d / 'fake.c').write_text(FAKE)
    (d / 'caller.c').write_text(CALLER)
    run(*generate, d / 'small.c', d / 'caller.c')
    names = re.findall(r'^    "(vk\w+)",$', (d / 'small.c').read_text(), re.M)
    assert names == ['vkCmdDraw', 'vkCmdPipelineBarrier', 'vkCmdSetDepthBias', 'vkCreateInstance', 'vkQueueSubmit'], names
    # The functions a made-up library doesn't have for Android's window system are not needed here
    small = (d / 'small.c').read_text().replace('#define VK_USE_PLATFORM_ANDROID_KHR\n', '')
    (d / 'small.c').write_text(small)
    for name, extra in (('libvulkan.so', ['-DID=1', '-DALL']), ('other.so', ['-DID=2', '-DALL']), ('part.so', ['-DID=3'])):
        run('cc', *flags, '-shared', '-fPIC', *extra, '-o', d / name, d / 'fake.c')
    run('cc', *flags, '-UNDEBUG', '-o', d / 'caller', d / 'caller.c', d / 'small.c', '-ldl', f'-Wl,-rpath,{d}')
    run(d / 'caller', d / 'other.so', d / 'part.so', cwd=d, env={**os.environ, 'DYLD_LIBRARY_PATH': str(d), 'LD_LIBRARY_PATH': str(d)})

    sources = [p for g in ('gfx/vulkan/*.c', 'gfx/vulkan/engine/*.c', 'gfx/vulkan/engine/*.cpp', 'gfx/vulkan/engine/*.h', 'android/*.cpp') for p in sorted((REPO / 'dm').glob(g))]
    run(*generate, d / 'vk_table.c', *sources)
    count = len(re.findall(r'^    "vk\w+",$', (d / 'vk_table.c').read_text(), re.M))
    (d / 'user.c').write_text('#include <vulkan/vulkan.h>\nvoid user(VkCommandBuffer c) { vkCmdDraw(c, 3, 1, 0, 0); vkCmdDraw(c, 6, 1, 0, 0); }\n')
    lib = d / 'libtable.so'
    run(tools / 'bin/clang', '--target=aarch64-linux-android33', '-O2', '-Wall', '-Werror', '-fPIC', '-fvisibility=hidden', '-I', ANDROID, '-shared', '-Wl,-Bsymbolic',
        '-Wl,--no-undefined', '-o', lib, d / 'vk_table.c', '-x', 'c', '-fvisibility=default', d / 'user.c', '-ldl')
    code = functions(tools / 'bin/llvm-objdump', lib)
    jumps = {n: c for n, c in code.items() if n.startswith('vk')}
    assert len(jumps) == count > 100, (len(jumps), count)
    stack = 0
    for name, c in jumps.items():
        # With more than eight arguments the compiler also lifts those on the stack and puts them back where they were
        rest = [i for i in c if not re.match(r'(ldr|str|ldp|stp) .*\[sp', i)]
        assert [i.split()[0] for i in rest] == ['adrp', 'ldr', 'br'], (name, c)
        stack += rest != c
    assert stack <= 2, stack
    assert sum(bool(re.match(r'(bl|b) .*<vkCmdDraw>$', i)) for i in code['user']) == 2, code['user']
    print(f'PASS: calls reach the driver that is set, an incomplete one is refused; {count} functions, each a load and a jump, {stack} of them with arguments on the stack')


if __name__ == '__main__':
    if len(sys.argv) > 2:
        main(sys.argv[1], sys.argv[2])
    else:
        with tempfile.TemporaryDirectory() as t:
            main(sys.argv[1], t)
