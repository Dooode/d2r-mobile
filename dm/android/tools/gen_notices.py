#!/usr/bin/env python3
"""The license texts that have to come with the app, in one file inside it: res/raw/notices.txt. Written again with  gen_notices.py
check.sh runs  gen_notices.py --check.  Not in it, because they are files of their own in the app: adrenotools_bsd.txt and alegreya_sans_ofl.txt beside it, and in
assets/builder.zip the texts of everything that builds the game files (licenses/, python/licenses/, numpy's own folder)."""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
OUT = ROOT / "dm/android/app/src/main/res/raw/notices.txt"
PARTS = [
    ("D2R Mobile, the original project and this fork; parts from D2R-Rakanishu by N1v0k\nhttps://github.com/jhaizhou-ops/d2r-mobile, https://github.com/N1v0k/D2R-Rakanishu", "LICENSE"),
    ("libdeflate\nhttps://github.com/ebiggers/libdeflate", "dm/third_party/libdeflate/COPYING"),
    ("bcdec\nhttps://github.com/iOrange/bcdec", "dm/third_party/bcdec/LICENSE"),
    ("nvn.h\nMIT License, its author is named in the file", "dm/gfx/nvn/include/nvn.h"),
    ("SPIR-V headers\nhttps://github.com/KhronosGroup/SPIRV-Headers", "dm/third_party/spirv-tools/spirv-headers/LICENSE"),
    ("SPIRV-Tools, and the Kotlin standard library (copyright JetBrains s.r.o. and Kotlin Programming Language contributors)\nhttps://github.com/KhronosGroup/SPIRV-Tools, https://github.com/JetBrains/kotlin", "dm/third_party/spirv-tools/LICENSE"),
]

def text(file):
    t = (ROOT / file).read_text(encoding="utf-8")
    if file.endswith(".h"): t = re.match(r"\s*/\*(.*?)\*/", t, re.S)[1]   # the license is the comment at the top
    return t.strip("\n")

def main():
    whole = ("\n\n" + "=" * 78 + "\n\n").join(f"{name}\n\n{text(f)}" for name, f in PARTS) + "\n"
    if "--check" not in sys.argv: OUT.write_text(whole, encoding="utf-8"); print(f"{OUT.relative_to(ROOT)}: {len(PARTS)} parts"); return 0
    if OUT.is_file() and OUT.read_text(encoding="utf-8") == whole: print("notices: as in the source"); return 0
    print("notices.txt is not what the license files say. Run dm/android/tools/gen_notices.py"); return 1

if __name__ == "__main__": sys.exit(main())
