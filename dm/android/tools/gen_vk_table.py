#!/usr/bin/env python3
"""Write the table through which the app calls Vulkan, so that it can be pointed at another driver.

    gen_vk_table.py <folder with vulkan_core.h and vulkan_android.h> <vk_table.c to write> <source files...>

Linked against libvulkan.so, every vk… call goes to the system's driver. The generated file defines those functions itself: each one
jumps to the address in a table, and dm_vk_table_use() (vk_table.h) fills the table from a library. The jump is the same load and
branch that the linker's own stub for a function in another library does, so a call takes no longer than before; test_vk_table.py
looks at the machine code.

Only the functions the sources call get an entry. If one were overlooked, the app would not link.

After the idea of D2R-Rakanishu 1.1.0 by N1v0k (MIT), whose forwarders look up each function at its first call.
"""
import pathlib
import re
import sys

PROTOTYPE = re.compile(r'VKAPI_ATTR\s+([^;{}]+?)\s+VKAPI_CALL\s+(vk\w+)\s*\(([^;]*?)\)\s*;', re.S)
# Comments and strings: a name in them is not a call, and vkGetDeviceProcAddr("…") asks for functions libvulkan.so doesn't export
NOT_CODE = re.compile(r'//[^\n]*|/\*.*?\*/|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])*\'', re.S)


def prototypes(text):
    return {name: (' '.join(ret.split()), ' '.join(params.split())) for ret, name, params in PROTOTYPE.findall(text)}


def calls(text):
    return set(re.findall(r'\b(vk[A-Z]\w*)\s*\(', NOT_CODE.sub(' ', text)))


def argument_names(params):
    if params in ('', 'void'):
        return []
    return [re.search(r'(\w+)\s*(?:\[[^\]]*\]\s*)?$', p).group(1) for p in params.split(',')]


def table(known, used):
    names = sorted(used & known.keys())
    out = ['// Written by dm/android/tools/gen_vk_table.py, do not edit', '#define VK_USE_PLATFORM_ANDROID_KHR', '#include <vulkan/vulkan.h>',
           '#include "vk_table.h"', '', f'enum {{ COUNT = {len(names)} }};', 'static PFN_vkVoidFunction table[COUNT];', 'static const char *const names[COUNT] = {']
    out += [f'    "{n}",' for n in names] + ['};', '']
    for i, n in enumerate(names):
        ret, params = known[n]
        out.append(f'VKAPI_ATTR {ret} VKAPI_CALL {n}({params}) {{ {"" if ret == "void" else "return "}((PFN_{n})table[{i}])({", ".join(argument_names(params))}); }}')
    return '\n'.join(out) + '\n\n#include "vk_table.inc"\n', names


def main(argv):
    if len(argv) < 4:
        sys.exit(__doc__)
    headers, target = pathlib.Path(argv[1]), pathlib.Path(argv[2])
    known = {}
    for h in ('vulkan_core.h', 'vulkan_android.h'):
        known.update(prototypes((headers / h).read_text(encoding='utf-8')))
    used = set()
    for s in argv[3:]:
        used |= calls(pathlib.Path(s).read_text(encoding='utf-8'))
    text, names = table(known, used)
    if 'vkCreateInstance' not in names or 'vkQueueSubmit' not in names:
        sys.exit(f'gen_vk_table: found only {len(names)} Vulkan calls, the headers or the sources are not what they were')
    if not target.exists() or target.read_text(encoding='utf-8') != text:
        target.write_text(text, encoding='utf-8')


if __name__ == '__main__':
    main(sys.argv)
