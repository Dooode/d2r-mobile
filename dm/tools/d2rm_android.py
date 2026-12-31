#!/usr/bin/env python3
# 安卓版的导入包：用你自己的游戏文件，在电脑上做出发布页那个安卓 App（不含任何游戏内容）缺的全部东西，放进一个文件夹，拷进手机，App 打开时自己导入。
#   做出来的是 <输出目录>/android/：out/（改写后的游戏程序与配套表）、shaders/（Vulkan 着色器包）、overlay/（触屏覆盖层与界面素材）、
#   overlay_variants/（「物品注释与旧译名」等走覆盖层的开关打开时用的覆盖层）、
#   derived.tsv（几张从游戏文件生成的数据表）、pack_info.txt（做给哪一版 App）。游戏文件只在本机读，不上传；这个文件夹里有游戏内容，请只自己用，不要分发。
# 用法：d2rm_android.py [--warm-seed <预热种子>] [--shell <壳 zip>] <游戏文件目录> <输出目录>
#   游戏文件目录 = Switch 版 3.3.94012 的 Update 目录，里面有 ExeFS/{main,sdk} 与 RomFS/data/…（怎么从自己的游戏导出）
#   工作目录（缓存与中间产物）：环境变量 DM_ROOT，缺省 ~/dm-work；每一步做过就跳过
#   --warm-seed <文件>：把预热种子放进包里的 shaders/（不给就不带；种子放在仓库外，免得被提交）。首次启动、还没有自己的管线列表时，引擎按种子先建好
#     别的设备见过的管线，第一次进战斗不卡；见 dm/android/README.zh-CN.md「着色器包」一节。种子在读参数时就先核一遍（在不在、格式对不对）
#   --shell <壳 zip>：发布页同一版本的 D2RMobile-shell-build-input.zip。用里面这个平台预编的着色器翻译工具与贴图解排布库（Windows、Apple 芯片 Mac 有），就不用装 .NET SDK 和 clang；
#     只取 zip 顶层 Tools/ 里的工具，壳的产物代号必须与这份源码一致
# 之后：把 android 文件夹整个拷到手机的 Download/S2X/D2R Mobile/ 下（和放游戏资源的 data 文件夹并排），打开 App 就会导入；导入完可以删掉这份。
# 需要：Python 3.9+ 与 pillow numpy lz4 capstone；.NET SDK（编着色器翻译工具；给了 --shell 或 DM_XLATE_PREBUILT 就不用）；clang（编贴图解排布库；给了 --shell 或 DM_DESWIZZLE_LIB 就不用）；
#   Vulkan SDK 里的 spirv-opt、spirv-val、glslc
#   （Mac：brew install spirv-tools shaderc；Windows / Linux：LunarG Vulkan SDK；glslc 也可以用安卓 NDK 里的）。缺什么本工具开头会逐项报。
# 它做的事与 d2rm_pack.py（iOS 壳）同一套：改写游戏程序换成安卓目标，着色器翻成 Vulkan 用的包（dm/gfx/tools/dmsh_vk.py）而不是 Metal 库。
# 鸿蒙：d2rm_android.py --target ohos <游戏文件目录> <输出目录>，写出 <输出目录>/harmony/dm/：改写目标换成鸿蒙（out/ 与安卓不能共用），着色器包与安卓同一份，
#   另加 ui-art/（技能键标签 lbl_* 与技能剪影 sil_*，各 9 张，取自底栏素材生成器的输出）；把 dm 文件夹拷进手机上和游戏资源 data 并排的「D2R Mobile」文件夹，应用导入时选它。
# The Android import pack: from your own game files, make on a computer everything the Android App on the release page (which contains no game content) lacks, put it in one folder, copy it to the phone, and the App imports it when opened.
#   The result is <output directory>/android/: out/ (the rewritten game program and its tables), shaders/ (Vulkan shader bundles), overlay/ (touch overlay and UI art),
#   overlay_variants/ (the overlays used when switches that go through the overlay, such as "item notes and old names", are on),
#   derived.tsv (a few data tables generated from the game files), pack_info.txt (which App release it is for). Game files are only read on this machine, never uploaded; this folder contains game content, keep it to yourself and do not distribute it.
# Usage: d2rm_android.py [--warm-seed <seed file>] [--shell <shell zip>] <game files directory> <output directory>
#   game files directory = the Update directory of the Switch version 3.3.94012, with ExeFS/{main,sdk} and RomFS/data/... (how to export them from your own game: docs/GAME_FILES)
#   working directory (caches and intermediate products): environment variable DM_ROOT, default ~/dm-work; each step that is done is skipped
#   --warm-seed <file>: put the warm-up seed into the pack's shaders/ (none without the option; keep seeds outside the repository so they are not committed). On a first launch,
#     before the engine has a pipeline list of its own, it builds the pipelines other devices saw from the seed, so the first fight does not stutter; see "Shader bundles" in
#     dm/android/README.md. The seed is checked as soon as the arguments are read (that it exists and parses)
#   --native <folder>: translate the shaders with the programs dm/android/shaders/build_xlate.sh puts there, all in one process. Same files in about half the time or less, and neither
#     the .NET SDK nor SPIRV-Tools nor glslc is needed. This is how a handheld builds the pack
#   --without-shaders: leave the shaders out, to compare everything else quickly. The App cannot use such a pack
#   --shell <shell zip>: D2RMobile-shell-build-input.zip from the release page of the same version. Its prebuilt shader translator and texture deswizzle library for this platform
#     (Windows and Apple-silicon Macs have them) are used, so neither the .NET SDK nor clang is needed; only the tools in the zip's top-level Tools/ are used, and the shell's product code must match this source
# Then: copy the whole android folder to Download/S2X/D2R Mobile/ on the phone (next to the data folder with the game resources); opening the App imports it, and afterwards this copy can be deleted.
# Needs: Python 3.9+ with pillow numpy lz4 capstone; the .NET SDK (to build the shader translation tool; not needed with --shell or DM_XLATE_PREBUILT); clang (to build the texture
#   deswizzle library; not needed with --shell or DM_DESWIZZLE_LIB); spirv-opt, spirv-val and glslc from the Vulkan SDK
#   (Mac: brew install spirv-tools shaderc; Windows / Linux: the LunarG Vulkan SDK; glslc can also come from the Android NDK). The tool lists anything missing at the start.
# It does the same as d2rm_pack.py (the iOS shell): the game program is rewritten for the Android target, and the shaders become the bundles Vulkan uses (dm/gfx/tools/dmsh_vk.py) instead of a Metal library.
# HarmonyOS: d2rm_android.py --target ohos <game files directory> <output directory> writes <output directory>/harmony/dm/: the game program is rewritten for HarmonyOS (out/ cannot be shared with Android), the shader bundles are the same as Android's,
#   plus ui-art/ (9 skill-button labels lbl_* and 9 skill silhouettes sil_*, taken from the bottom-bar art generator's output); copy the dm folder into a "D2R Mobile" folder on the phone next to the data folder with the game resources, and pick that folder when the app asks to import.
import concurrent.futures, contextlib, glob, hashlib, os, shutil, struct, subprocess, sys, threading, time

HERE = os.path.dirname(os.path.abspath(__file__)); DM = os.path.dirname(HERE); IOS = os.path.join(DM, 'ios'); GT = os.path.join(DM, 'gfx', 'tools')
sys.path.insert(0, HERE); from d2rm_pack import ROOT, PY, MODS, Killed, say, die, run, step, game_layout, place_xlate, xlate_ready, xlate_prebuilt, read_shell, plat, place_deswizzle   # 共用 iOS 壳工具的执行与跳步框架（含 Windows 换行处理） | the run-and-skip framework shared with the iOS shell tool (including the Windows line-ending handling)
import pack_tools


def report_tools(dotnet, shader_tools=True):
    """Name the tools whose version isn't the pinned one (pack_tools.py). Not an error: the pack works, but some files may differ from other people's"""
    bad = pack_tools.differences(pack_tools.found(dotnet=bool(dotnet), shaders=shader_tools))
    if shader_tools and not dotnet: bad.append('shader translator: a finished one is used, its .NET version is unknown')
    for b in bad: say('Not the pinned version: ' + b)
    return bad


def inputs_key(files, *settings):
    """SHA-256 over the names and contents of the files a step reads, and over its settings"""
    h = hashlib.sha256(repr(settings).encode())
    for f in files:
        with open(f, 'rb') as o: data = o.read()
        h.update(('\0%s\0%d\0' % (os.path.basename(f), len(data))).encode()); h.update(data)
    return h.hexdigest()


def keyed_step(name, folder, key, complete, fn):
    """step() for a cached folder: reuse it only when it is complete and was made from the same inputs. Otherwise empty it and make it again.
    The key is next to the folder, not inside, because everything in out/ goes into the pack. It is written last, so a step that broke off doesn't count"""
    record = folder + '.inputs.sha256'
    def done():
        try:
            with open(record) as f: return f.read().strip() == key and complete()
        except OSError: return False
    def make():
        if os.path.exists(record): os.remove(record)
        shutil.rmtree(folder, ignore_errors=True); os.makedirs(folder); fn()
        with open(record, 'w') as f: f.write(key + '\n')
    step(name, done, make)


class Steps:
    """The steps of a build. Each finished one leaves a mark in the staging folder. With --for-app a build that was stopped goes on after the last mark, as
    long as the key is the same, and lines that start with @ tell the app where the build is. Without it every build starts from nothing.
    A step that failed is another matter than a stopped one: what it left may be the reason, so the next build starts from nothing too"""
    def __init__(self, stage, app=False, key=''):
        self.app = app; self.marks = os.path.join(stage, '.done'); record = os.path.join(self.marks, 'key')
        try:
            with open(record) as f: same = f.read() == key
        except OSError: same = False
        if not (app and same): shutil.rmtree(stage, ignore_errors=True); os.makedirs(self.marks)
        self.tell('continue' if app and same else 'new')
        if not app or same: return
        with open(record, 'w') as f: f.write(key)

    def tell(self, *words):
        if self.app: print('@' + ' '.join(map(str, words)), flush=True)

    def __call__(self, name, fn, *made):
        """made: what to delete before the step begins again. A step without it can go on in the middle"""
        mark = os.path.join(self.marks, name); self.tell('step', name)
        if os.path.exists(mark): return
        for x in made: shutil.rmtree(x, ignore_errors=True)
        try: fn()
        except Killed: raise   # by Android, when memory is short, so the next build may go on
        except (Exception, SystemExit):
            with contextlib.suppress(OSError): os.remove(os.path.join(self.marks, 'key'))
            raise
        open(mark, 'w').close()

    @contextlib.contextmanager
    def counted(self, folder, ending, total):
        """Tells the app once a second how many files of a step are there"""
        if not self.app: yield; return
        end = threading.Event()
        def look():
            while not end.wait(1):
                with contextlib.suppress(OSError): self.tell('part', sum(f.endswith(ending) for f in os.listdir(folder)), total)
        t = threading.Thread(target=look, daemon=True); t.start()
        try: yield
        finally: end.set(); t.join()


def build_key(game, native):
    """For --for-app: everything the result depends on. The sources are all files next to this script, because the app has only those a build needs.
    Not counted: what gen_assets.py puts between them, or the first build would not know itself again"""
    own = os.path.join(IOS, 'Sources', ''); made = (own + os.path.join('TouchArt', 'dm_native_'), own + 'dm_touch_native_art.c')
    files = [os.path.join(d, f) for d, _, fs in os.walk(DM) if os.path.basename(d) != '__pycache__' for f in fs if not os.path.join(d, f).startswith(made)]
    return inputs_key([os.path.join(game, f) for f in ('ExeFS/main', 'ExeFS/sdk', 'RomFS/data/build_manifest.psv')] + sorted(files) + [native[0], native[1]] + native[2],
                      *(pack_tools.package(n) for n in pack_tools.PIP))


# 有预编的着色器翻译工具（--shell 给的壳 zip 里这个平台的那份，或环境变量 DM_XLATE_PREBUILT）就不用 .NET SDK：
# 发布页的壳 zip 里带 NativeAOT 单文件版（Windows 的是 Tools/dmsh_xlate/win-x64/dmsh_xlate.exe），Windows 上不必装 .NET、也不必配 NuGet 源（#243）
# With a prebuilt shader translator (this platform's copy in the shell zip given with --shell, or DM_XLATE_PREBUILT) the .NET SDK is not needed:
# the release page's shell zip carries NativeAOT single files (on Windows Tools/dmsh_xlate/win-x64/dmsh_xlate.exe), so Windows needs neither .NET nor a NuGet source (#243)
def check_env(game, z=None, shader_tools=True):   # shader_tools=False: --native or --without-shaders, so .NET, SPIRV-Tools and glslc aren't needed
    bad = []
    for m in ('PIL', 'numpy', 'lz4', 'capstone'):
        try: __import__(m)
        except Exception: bad.append('Python 包 %s：%s -m pip install %s' % (m, PY, ' '.join('%s==%s' % (n, pack_tools.PINS[n]) for n in pack_tools.PIP)))
    dotnet = None
    if shader_tools and not xlate_prebuilt(z):
        dotnet = shutil.which('dotnet') or (os.path.expanduser('~/.dotnet/dotnet') if os.path.exists(os.path.expanduser('~/.dotnet/dotnet')) else None)
        if not dotnet: bad.append('.NET SDK（dotnet）：https://dotnet.microsoft.com/download' + ('' if z else '；或者用 --shell 给出同一发布版的壳 zip（发布页的 D2RMobile-shell-build-input.zip），改用里面预编的翻译工具'))
    # 贴图解排布库：界面素材脚本（romfs_art.py 等）读游戏贴图要用。壳里有这个平台的预编版（Tools/deswizzle/<平台>/）就用它；
    # 没有就由脚本当场用 clang 编（Windows 上 clang 还要 VS 的 C++ 工具，#243），所以在这里先查 clang，免得做到一半才失败
    # Texture deswizzle library: the interface-art scripts (romfs_art.py and others) need it to read the game's textures. The shell's prebuilt copy for this platform
    # (Tools/deswizzle/<platform>/) is used when there is one; otherwise the scripts build it with clang on the spot (on Windows clang also needs the VS C++ tools, #243),
    # so clang is checked here rather than failing halfway through
    have_dsw = place_deswizzle(z) if z else bool(os.environ.get('DM_DESWIZZLE_LIB'))
    if not have_dsw and not shutil.which('clang'): bad.append('clang（界面素材脚本现编贴图解排布库用）：https://releases.llvm.org/' + ('' if z else '；或者用 --shell 给出同一发布版的壳 zip，改用里面预编的库'))
    for t in ('spirv-opt', 'spirv-val') if shader_tools else ():
        if not shutil.which(t): bad.append('%s：Vulkan SDK（https://vulkan.lunarg.com/），Mac 上 brew install spirv-tools' % t)
    if shader_tools and shutil.which('spirv-opt') and b'--trim-capabilities' not in subprocess.run(['spirv-opt', '--help'], stdout=subprocess.PIPE, stderr=subprocess.STDOUT).stdout:
        bad.append('spirv-opt 版本太旧（%s，没有 --trim-capabilities）：换新版 Vulkan SDK 的（spirv-opt --help 里要有这一项）；安卓 NDK 自带的那份也太旧，别让它排在 PATH 前面' % shutil.which('spirv-opt'))
    sys.path.insert(0, GT); import pack_builtin_queries
    try: shader_tools and pack_builtin_queries.find_glslc(None)
    except SystemExit: bad.append('glslc：Vulkan SDK 或安卓 NDK 里都有（Mac 上 brew install shaderc），也可以用环境变量 GLSLC 指过去')
    for f in ('ExeFS/main', 'ExeFS/sdk', 'RomFS/data/build_manifest.psv'):
        if not os.path.isfile(os.path.join(game, f)): bad.append('游戏文件 %s（在 %s 下没找到）' % (f, game))
    if bad: die('还缺 %d 项：\n  - %s' % (len(bad), '\n  - '.join(bad)))
    if dotnet and not os.environ.get('DOTNET_ROOT'):   # 翻译工具启动时自己找 .NET 运行时，理由见 d2rm_pack.check_env | the translation tool finds the .NET runtime itself at startup; see d2rm_pack.check_env for why
        import re
        r = subprocess.run([dotnet, '--list-runtimes'], stdout=subprocess.PIPE, stderr=subprocess.DEVNULL)
        m = re.search(r'^Microsoft\.NETCore\.App \S+ \[(.*)[/\\]shared[/\\]Microsoft\.NETCore\.App\]', r.stdout.decode('utf-8', 'replace'), re.M)
        if m: os.environ['DOTNET_ROOT'] = m.group(1)
    return dotnet


# --shell：打开壳 zip，只取顶层 Tools/ 里的预编工具（目前用的是着色器翻译工具），装进手机的东西不从壳里拿。
# 壳与源码必须是同一个发布版：产物代号对不上就停（与 d2rm_pack.py 同一条规矩），免得用别的版本的翻译工具翻出对不上的着色器。
# --shell: open the shell zip and use only the prebuilt tools in its top-level Tools/ (for now the shader translator); nothing that goes onto the phone comes from the shell.
# Shell and source must be from the same release: a different product code stops here (the same rule as d2rm_pack.py), so a translator from another release cannot make mismatched shaders.
def open_shell_tools(shell, P):
    if not os.path.isfile(shell): die('没有这个壳文件：%s' % shell)
    z, _, _, info, _ = read_shell(shell)
    if info.get('PRODUCT') != P: die('壳与这份源码不是同一版：壳的产物代号是 %s，这份源码是 %s。请用与源码同一个发布版本的壳 zip' % (info.get('PRODUCT'), P))
    if not xlate_prebuilt(z): say('壳里没有 %s 的预编着色器翻译工具，照旧用 .NET SDK 编' % plat())
    return z


def warm_seed_records(data):
    """预热种子的记录数与着色器键：每条记录 = 'XLPW'、阶段数、各阶段的着色器键、管线键字数、管线键（引擎 warm::start 读的格式）；格式不对抛 ValueError
    | The warm-up seed's record count and shader keys: each record = 'XLPW', stage count, the stages' shader keys, pipeline-key word count, pipeline key (the format the engine's warm::start reads); ValueError when malformed"""
    i, records, keys = 0, 0, set()
    while i < len(data):
        if i + 8 > len(data) or struct.unpack_from('<I', data, i)[0] != 0x57504c58: raise ValueError('第 %d 字节不是一条记录的开头' % i)
        stages, = struct.unpack_from('<I', data, i + 4); i += 8
        if stages > 5: raise ValueError('一条记录有 %d 个阶段' % stages)
        for _ in range(stages):
            if i + 4 > len(data): raise ValueError('记录不完整')
            n, = struct.unpack_from('<I', data, i); i += 4
            if n > 256 or i + n > len(data): raise ValueError('着色器键长 %d' % n)
            keys.add(data[i:i + n].decode('ascii', 'replace')); i += n
        if i + 4 > len(data): raise ValueError('记录不完整')
        count, = struct.unpack_from('<I', data, i); i += 4
        if count > 4096 or i + 4 * count > len(data): raise ValueError('管线键 %d 字' % count)
        i += 4 * count; records += 1
    return records, keys


def warm_seed_load(path):
    """读参数时就核预热种子：文件在、格式对、不是空的，不对就退出（免得翻译完着色器、两分钟后才失败）；返回 (路径, 内容, 记录数, 着色器键)，没给种子返回 None
    | Check the warm-up seed as soon as the arguments are read: the file exists, parses and is not empty, otherwise exit (rather than failing two minutes in,
    after the shader translation); returns (path, data, record count, shader keys), None without a seed"""
    if not path: return None
    if not os.path.isfile(path): die('没有这个预热种子：%s' % path)
    data = open(path, 'rb').read()
    try: records, keys = warm_seed_records(data)
    except ValueError as e: die('预热种子 %s 读不了：%s' % (path, e))
    if not records: die('预热种子 %s 是空的' % path)
    return path, data, records, keys


def warm_seed(seed, shaders):
    """把核过的预热种子（warm_seed_load 的结果）放进包的 shaders/（引擎首次启动读 shaders/vk-pipeline-list.seed）；着色器键要和这套包对得上。
    返回记进 pack_info.txt 的指纹，没有种子返回 None
    | Put the checked warm-up seed (what warm_seed_load returned) into the pack's shaders/ (the engine reads shaders/vk-pipeline-list.seed on a first launch);
    its shader keys must match this bundle set. Returns the fingerprint for pack_info.txt, None without a seed"""
    if not seed: return None
    path, data, records, keys = seed
    have = {f[:-4] for f in os.listdir(shaders) if f.endswith('.xgs')}
    missing = sorted(keys - have)
    if len(missing) == len(keys): die('预热种子 %s 的 %d 个着色器键在这套包里一个都没有：它不是用这版着色器录的' % (path, len(keys)))
    if missing: say('预热种子里 %d 个着色器键不在这套包里（例如 %s）：那些管线预热时建不了，只是跳过' % (len(missing), missing[0]))
    shutil.copyfile(path, os.path.join(shaders, 'vk-pipeline-list.seed'))
    digest = hashlib.sha256(data).hexdigest()[:16]
    say('预热种子：%d 条管线、%d 个着色器（%s，来自 %s）' % (records, len(keys), digest, path))
    return digest


def native_parts(folder):
    """What dm/android/shaders/build_xlate.sh made: (dmsh_run, translator library, the 4 query kernels)"""
    exe = os.path.join(folder, 'dmsh_run'); lib = glob.glob(os.path.join(folder, 'libdmsh_xlate.*')); queries = sorted(glob.glob(os.path.join(folder, 'queries', '*.xgs')))
    if not os.path.isfile(exe) or len(lib) != 1 or len(queries) != 4: die('--native: %s is not a complete output folder of build_xlate.sh' % folder)
    return exe, lib[0], queries


def native_shaders(parts, main, packs, out, stage, steps):
    """The same bundles as dmsh_vk.py makes with its three programs per shader, see dm/android/shaders. Both halves can go on in the middle"""
    exe, lib, queries = parts; vk = [PY, os.path.join(GT, 'dmsh_vk.py')]; threads = int(os.environ.get('J', min(8, os.cpu_count() or 4)))
    jobs = os.path.join(stage, 'jobs.bin'); results = os.path.join(stage, 'results'); work = os.path.join(stage, 'work')
    shutil.rmtree(work, ignore_errors=True); os.makedirs(work)
    env = {'MAIN': main, 'WORK': work}
    def count():
        with open(jobs, 'rb') as f: return struct.unpack_from('<I', f.read(12), 8)[0] if steps.app else 0
    def translate():
        os.makedirs(results, exist_ok=True)
        run(vk + ['--write-jobs', packs, jobs], env=env, what='preparing the shaders')
        with steps.counted(results, '.res.json', count()):
            say(run([exe, lib, jobs, results, str(threads)], log=os.path.join(stage, 'shaders.log'), what='translating the shaders').splitlines()[-1])
    def finish():
        os.makedirs(out, exist_ok=True)
        n = max(1, min(threads // 2, 4))   # half: four of these at once took the Thor from 55 to 82 C within a second
        with steps.counted(out, '.xgs', count()), concurrent.futures.ThreadPoolExecutor(n) as pool:
            for f in [pool.submit(run, vk + ['--finish', jobs, results, out, '%d/%d' % (i, n)], env=env, what='packing the shaders') for i in range(n)]: f.result()
        for q in queries: shutil.copyfile(q, os.path.join(out, os.path.basename(q)))
    steps('translate', translate); steps('pack', finish)


def make_shaders(game, romfs, stage, sh, z, dotnet, native, steps):
    packs = os.path.join(ROOT, 'build', 'cache', 'dm', 'dmsh')
    unpack = os.path.join(HERE, 'unpack_shaders.py')
    # The manifest holds the MD5 of every file in the archives, and dmx.py checks it when it takes a file out. So the manifest stands for the 5.6 GB behind it
    steps.tell('step', 'unpack')
    keyed_step('取着色器包（162 个）', packs, inputs_key([os.path.join(romfs, 'data', 'build_manifest.psv'), os.path.join(HERE, 'dmx.py'), unpack]), lambda: len(os.listdir(packs)) == 162,
               lambda: run([PY, unpack, os.path.join(romfs, 'data'), packs], what='取着色器包'))
    t0 = time.time()
    if native:
        say('Translating all shaders in one process'); native_shaders(native, os.path.join(game, 'ExeFS', 'main'), packs, sh, stage, steps)
        say('着色器 %d 个（%d 秒）' % (len(os.listdir(sh)), time.time() - t0)); return
    xl = os.path.join(ROOT, 'build', 'gfx', 'dmsh_xlate'); exe = os.path.join(xl, 'dmsh_xlate.exe' if os.name == 'nt' else 'dmsh_xlate')
    if xlate_prebuilt(z): step('编译着色器翻译工具', lambda: os.path.isfile(exe) and xlate_ready(xl, z), lambda: place_xlate(xl, z))
    else:
        sources = sorted(os.path.join(d, f) for top in (os.path.join(GT, 'dmsh_xlate'), os.path.join(DM, 'third_party', 'ryujinx')) for d, _, fs in os.walk(top) for f in fs
                         if not {'bin', 'obj'} & set(os.path.relpath(d, top).split(os.sep)))
        keyed_step('编译着色器翻译工具', xl, inputs_key(sources, subprocess.run([dotnet, '--version'], stdout=subprocess.PIPE).stdout), lambda: os.path.isfile(exe),
                   lambda: run([dotnet, 'publish', os.path.join(GT, 'dmsh_xlate'), '-c', 'Release', '-o', xl, '-v', 'quiet'], what='编译着色器翻译工具'))
    t0 = time.time(); say('翻译全部着色器（约 2 分钟）')
    run([PY, os.path.join(GT, 'dmsh_vk.py'), packs, sh], env={'XLATE': exe, 'MAIN': os.path.join(game, 'ExeFS', 'main'), 'WORK': stage}, log=os.path.join(stage, 'shaders.log'), what='翻译着色器')
    q = os.path.join(stage, 'queries'); run([PY, os.path.join(GT, 'pack_builtin_queries.py'), '--output', q], what='编查询核')
    for f in os.listdir(q):
        if f.endswith('.xgs'): shutil.move(os.path.join(q, f), os.path.join(sh, f))
    n = len([f for f in os.listdir(sh) if f.endswith('.xgs')]); say('着色器 %d 个（%d 秒）' % (n, time.time() - t0))


def main():
    args = sys.argv[1:]; T = 'android'; seed = None; shell = None; native = None; shaders = True; app = False
    while args and args[0].startswith('--') and len(args) >= 2:
        if args[0] == '--without-shaders': shaders = False; args = args[1:]; continue
        if args[0] == '--for-app': app = True; args = args[1:]; continue
        if args[0] == '--native': native = native_parts(os.path.abspath(args[1]))
        elif args[0] == '--target': T = args[1]
        elif args[0] == '--warm-seed': seed = os.path.abspath(args[1])
        elif args[0] == '--shell': shell = os.path.abspath(args[1])
        else: break
        args = args[2:]
    if len(args) != 2 or T not in ('android', 'ohos') or app and not native: sys.exit('用法：d2rm_android.py [--target ohos] [--warm-seed <预热种子>] [--shell <壳 zip>] [[--for-app] --native <folder> | --without-shaders] <游戏文件目录> <输出目录>')
    seed = warm_seed_load(seed)
    game, dst = (os.path.abspath(x) for x in args)
    for st in (sys.stdout, sys.stderr):
        try: st.reconfigure(errors='replace')
        except Exception: pass
    if not os.path.isdir(game): die('没有这个游戏文件目录：%s' % game)
    game = game_layout(game)
    P = open(os.path.join(DM, 'PRODUCT')).readline().strip()
    z = open_shell_tools(shell, P) if shell else None
    own_tools = shaders and not native; dotnet = check_env(game, z, own_tools); odd_tools = report_tools(dotnet, own_tools)
    romfs = os.path.join(game, 'RomFS'); stage = os.path.join(ROOT, 'build', 'pack', T); steps = Steps(stage, app, build_key(game, native) if app else '')
    final = os.path.join(dst, 'android') if T == 'android' else os.path.join(dst, 'harmony', 'dm')
    say('产物代号 %s；做好的文件夹放在 %s' % (P, final))

    # 一、改写游戏程序（安卓 / 鸿蒙目标）
    # 1. Rewrite the game program (Android / HarmonyOS target)
    out = os.path.join(ROOT, 'build', 'cache', 'dm', 'out', P + '-' + T); settings = {'DM_TARGET': T, 'DM_RULESET': 'touch-run-v4'}
    def patch():
        for m in MODS: run([PY, os.path.join(HERE, 'patch_nso.py'), os.path.join(game, 'ExeFS', m), out, m], env=settings,
                           log=os.path.join(out, m + '.patch.log'), what='改写 ' + m)
    # The key covers everything patch_nso.py reads: the game program, its own sources, the address tables of newer game versions, the optional boot block list
    rewriter = [os.path.join(HERE, f) for f in ('patch_nso.py', 'port_addr.py')] + sorted(glob.glob(os.path.join(DM, 'host', 'dm_port_*.h')) + glob.glob(os.path.join(DM, 'data', 'bootlist_*.tsv')))
    key = inputs_key([os.path.join(game, 'ExeFS', m) for m in MODS] + rewriter, settings, os.environ.get('DM_PRIVATE_GATES'), pack_tools.package('capstone'), pack_tools.package('lz4'))
    def program():
        keyed_step('改写游戏程序', out, key, lambda: all(os.path.isfile(os.path.join(out, m + x)) for m in MODS for x in ('.patched.bin', '.gates.tsv')), patch)
        os.makedirs(os.path.join(stage, 'out'))
        for f in sorted(os.listdir(out)):
            if not f.endswith('.log'): shutil.copyfile(os.path.join(out, f), os.path.join(stage, 'out', f))
    steps('program', program, os.path.join(stage, 'out'))

    # 二、界面素材、技能图标索引与几张数据表
    # 2. UI art, the skill icon index and a few data tables
    say('从游戏文件生成界面素材')
    # Always made fresh, in the staging folder. In dm/ios/Gen gen_assets.py would skip itself, and it doesn't notice another Pillow, ui_text.tsv or texture code
    art = os.path.join(stage, 'art'); art_env = {'DM_ROMFS_SRC': romfs, 'DM_GEN_ASSETS': art}; gen = os.path.join(stage, 'gen')
    def pictures():
        run([PY, os.path.join(IOS, 'tools', 'gen_assets.py'), romfs], cwd=IOS, env=art_env, log=os.path.join(stage, 'gen_assets.log'), what='生成界面素材')
        os.makedirs(gen)
        run([PY, os.path.join(IOS, 'tools', 'native_art', 'generate.py'), romfs, '--output-dir', gen], what='生成技能图标')
        for name, gen_py in (('dm_vault_tab.h', 'gen_vault_table.py'), ('dm_hud_exp.h', 'gen_hud_exp.py')):
            with open(os.path.join(gen, name), 'w', encoding='utf-8') as f: f.write(run([PY, os.path.join(IOS, 'tools', gen_py), romfs], what='生成 ' + name))
        sys.path.insert(0, os.path.join(IOS, 'tools')); import shell_stubs
        say('数据表：经验 %d、部位 %d、仓库条目 %d、套装 %d、技能索引 %d' % shell_stubs.data(None, os.path.join(stage, 'derived.tsv'), gen))
    steps('pictures', pictures, art, gen)

    # 三、覆盖层（触屏布局、界面底图）+ 技能图集与 HUD 小图，最后写清单（App 启动时逐文件核对）
    # 3. Overlay (touch layout, UI base art) + skill atlases and small HUD images, then write the manifest (the App checks it file by file at startup)
    say('生成覆盖层')
    def overlay():
        # 安卓没有 iCloud（自定义页那一行只有 iOS / Mac 的 cloud_ios.m 读）：DM_OVERLAY_NO_ICLOUD=1 让 touch_layout.py 不出这一行
        # Android has no iCloud (only iOS / Mac cloud_ios.m reads that Custom page row): DM_OVERLAY_NO_ICLOUD=1 makes touch_layout.py leave the row out
        # Android plays the films with its own decoder (hle_movie.c): MOVIE_FFMPEG=1 keeps the game's Cinematics button, main menu and "hold to skip" text
        run([PY, os.path.join(IOS, 'tools', 'gen_romfs_overlay.py'), romfs, os.path.join(stage, 'overlay')], cwd=IOS, env=dict(art_env, **({'DM_OVERLAY_NO_ICLOUD': '1', 'MOVIE_FFMPEG': '1'} if T == 'android' else {})), log=os.path.join(stage, 'gen_overlay.log'), what='生成覆盖层')
        sys.path.insert(0, os.path.join(DM, 'android', 'tools')); import stage_touch_assets
        hud = os.path.join(art, 'NativeHUD', 'v4', 'hud_v4_ui')
        items = os.path.join(gen, 'ItemArt'); run([PY, os.path.join(DM, 'android', 'tools', 'gen_item_pics.py'), romfs, items], what='item pictures for the second screen')
        gate = os.path.join(gen, 'GateArt'); run([PY, os.path.join(DM, 'android', 'tools', 'gen_gate_pics.py'), romfs, gate], what='gate pictures for the loading screen')
        stage_touch_assets.stage(os.path.join(gen, 'TouchArt'), hud, items, gate, os.path.join(stage, 'overlay'))
        if T == 'ohos':   # 鸿蒙前端从 ui-art/ 取技能键标签与技能剪影（剪影是彩色原图，银灰在绘制时做，同 iOS） | the HarmonyOS front end takes the skill-button labels and skill silhouettes from ui-art/ (the silhouettes are the colour originals; the silver is applied when drawing, as on iOS)
            os.makedirs(os.path.join(stage, 'ui-art'))
            for n in ['lbl_main.png'] + ['lbl_f%d.png' % i for i in range(1, 9)] + ['sil_dm_native_skill_%d.png' % i for i in range(9)]:
                if not os.path.isfile(os.path.join(hud, n)): die('底栏素材里缺 %s（%s）' % (n, hud))
                shutil.copyfile(os.path.join(hud, n), os.path.join(stage, 'ui-art', n))
    steps('overlay', overlay, *(os.path.join(stage, x) for x in ('overlay', 'overlay_variants', 'ui-art')))

    # 四、着色器：取包 → 翻译工具 → 翻成 Vulkan 用的包；再加 4 个查询核（项目手写，现编）
    # 4. Shaders: get the packages → translation tool → translate into the bundles Vulkan uses; then add the 4 query kernels (written by the project, compiled here)
    sh = os.path.join(stage, 'shaders'); part = final + '.part'
    if app and os.path.isdir(os.path.join(part, 'shaders')) and not os.path.isdir(sh): shutil.move(os.path.join(part, 'shaders'), sh)   # stopped at the very end
    if shaders: make_shaders(game, romfs, stage, sh, z, dotnet, native, steps)
    # 预热种子（可选）随着色器包走：首次启动在第一场战斗之前就建好种子里的管线（dm/android/README.zh-CN.md「着色器包」一节）
    # The warm-up seed (optional) travels with the shader bundles: a first launch builds its pipelines before the first fight ("Shader bundles" in dm/android/README.md)
    seed_digest = warm_seed(seed, sh) if shaders else None

    # 五、放到输出目录：先写在旁边，齐了再换上（中途失败不留半份）
    # 5. Put it in the output directory: write it alongside first and swap it in once complete (a failure halfway leaves no half copy)
    with open(os.path.join(stage, 'pack_info.txt'), 'w', encoding='utf-8', newline='\n') as f:
        f.write('PRODUCT=%s\nTARGET=%s\nMADE=%s\n' % (P, T, time.strftime('%Y-%m-%dT%H:%M:%S')))
        if seed_digest: f.write('WARM_SEED=%s\n' % seed_digest)
    steps.tell('step', 'finish')
    shutil.rmtree(part, ignore_errors=True); os.makedirs(part)
    for x in ('out', 'overlay') + (('ui-art',) if T == 'ohos' else ()): shutil.copytree(os.path.join(stage, x), os.path.join(part, x))
    for x in ('derived.tsv', 'pack_info.txt'): shutil.copyfile(os.path.join(stage, x), os.path.join(part, x))
    # 走覆盖层的自定义开关（物品注释与旧译名，#191）：gen_romfs_overlay.py 在 overlay 旁边出了各开关组合的完整覆盖层，
    # 安卓 App 启动时按开关挑一份叠在 overlay 前面（jni_android.c）
    # Custom switches that go through the overlay (item notes and old translated names, #191): gen_romfs_overlay.py writes a complete overlay per
    # switch combination next to overlay; the Android App picks one by the switches at start and layers it in front of overlay (jni_android.c)
    if T == 'android' and os.path.isdir(os.path.join(stage, 'overlay_variants')): shutil.copytree(os.path.join(stage, 'overlay_variants'), os.path.join(part, 'overlay_variants'))
    if shaders: shutil.move(sh, os.path.join(part, 'shaders'))   # 590 MB: not twice on the disk
    shutil.rmtree(final, ignore_errors=True); os.replace(part, final)
    if app: shutil.rmtree(stage, ignore_errors=True)
    size = sum(os.path.getsize(os.path.join(d, f)) for d, _, fs in os.walk(final) for f in fs)
    if T == 'ohos': say('好了：%s（%.0f MB）。在手机上建一个「D2R Mobile」文件夹，把这个 dm 文件夹和游戏资源（%s 整个拷过去，叫 data）并排放进去，'
                        '打开应用按提示选「D2R Mobile」导入。这里面有游戏内容，请只自己用' % (final, size / 1048576, os.path.join(romfs, 'data')))
    else: say('好了：%s（%.0f MB）。把这个 android 文件夹整个拷到手机的 Download/S2X/D2R Mobile/ 下（游戏资源放在同一处的 data 文件夹：%s 整个拷过去），'
              '打开 App 会自己导入。这里面有游戏内容，请只自己用' % (final, size / 1048576, os.path.join(romfs, 'data')))

    if odd_tools: say('This pack was made with other tool versions than pinned, so some files may differ from other builds:\n  ' + '\n  '.join(odd_tools))


if __name__ == '__main__': main()
