#!/usr/bin/env python3
"""Makes a small game picture four times as large, with clean edges and its own colours, for gen_item_pics.py.

  sharpen.py --weights <realesr-general-x4v3.pth>     writes weights.f16 again from the file its authors published (sharpen.c and this need only weights.f16)

The network is realesr-general-x4v3 of Real-ESRGAN, Copyright (c) 2021 Xintao Wang, BSD 3-Clause (LICENSE in this folder):
https://github.com/xinntao/Real-ESRGAN/releases/tag/v0.2.5.0. weights.f16 has its 1,213,296 numbers in half precision, no value of a picture moves by a whole step.

A pack from a computer and one from a handheld have to be equal, byte for byte. So sharpen.c is compiled without fused multiply-add, and what is done here
uses only +, -, * and / on single numbers and Pillow's whole-number resizing: no exp(), no dot(), no sum() along an axis, whose results depend on the processor.
"""
import ctypes
import hashlib
import os
import shutil
import subprocess
import sys
import tempfile

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
SHA256 = '13d4125095db37003325373e4cbfd53900b749b8ec56bfb9113ebb96fba88cdb'   # of weights.f16. overlay_contract.py reads this file, so other weights are another pack
WIDE, LAYERS, PAD, TIMES = 64, 34, 8, 4
# exp(-n*n/72) for n = 0 to 15, in 65536ths of the sum over -15 to 15: what an eye sees from afar
FAR = (4400, 4340, 4162, 3883, 3523, 3109, 2669, 2228, 1809, 1429, 1097, 820, 596, 421, 289, 193)
_weights = _library = None


def shapes():
    for l in range(LAYERS):
        i, o = (3 if l == 0 else WIDE), (48 if l == LAYERS - 1 else WIDE)
        yield o, i, l < LAYERS - 1


def weights():
    """In the order sharpen.c reads: for each layer [9 neighbours][inputs][64 outputs], 64 offsets, 64 slopes."""
    global _weights
    if _weights is None:
        with open(os.path.join(HERE, 'weights.f16'), 'rb') as f: raw = f.read()
        if hashlib.sha256(raw).hexdigest() != SHA256: raise SystemExit('sharpen: weights.f16 is damaged')
        a = np.frombuffer(raw, '<f2').astype(np.float32); at = 0; out = []
        for o, i, slopes in shapes():
            k = np.zeros((9, i, WIDE), np.float32); k[:, :, :o] = a[at:at + o * i * 9].reshape(o, i, 9).transpose(2, 1, 0); at += o * i * 9
            b = np.zeros(WIDE, np.float32); b[:o] = a[at:at + o]; at += o; out += [k.ravel(), b]
            if slopes: out.append(a[at:at + WIDE]); at += WIDE
        assert at == len(a); _weights = np.concatenate(out)
    return _weights


def library():
    """sharpen.c, compiled when needed. DM_SHARPEN_LIB names a finished one (a handheld has no compiler). Without either, numpy does the same, slowly."""
    global _library
    if _library is None:
        path = os.environ.get('DM_SHARPEN_LIB'); folder = None
        if not path and shutil.which('clang'):
            folder = tempfile.mkdtemp(); path = os.path.join(folder, 'sharpen.dll' if os.name == 'nt' else 'sharpen.so')
            how = ['-Wl,/EXPORT:sharpen'] if os.name == 'nt' else ['-fPIC']
            done = subprocess.run(['clang', '-O2', '-ffp-contract=off', '-shared', *how, '-o', path, os.path.join(HERE, 'sharpen.c')], stderr=subprocess.PIPE)
            if done.returncode: path = None   # Windows without the C++ tools, for example
        if path:
            f = ctypes.CDLL(path).sharpen; p = np.ctypeslib.ndpointer(np.float32, flags='C'); f.argtypes = [p, p, ctypes.c_int, ctypes.c_int, p]; f.restype = ctypes.c_int
        else: f = plain
        if folder and os.name != 'nt': shutil.rmtree(folder)   # stays loaded; Windows keeps the file locked
        _library = f
    return _library


def plain(w, rgb, width, height, out):
    """sharpen.c in numpy: the same sums in the same order. Also what the test compares it with."""
    x = rgb.reshape(height, width, 3); at = 0
    for outputs, inputs, slopes in shapes():
        k = w[at:at + 9 * inputs * WIDE].reshape(9, inputs, WIDE); at += 9 * inputs * WIDE
        edge = np.zeros((height + 2, width + 2, inputs), np.float32); edge[1:-1, 1:-1] = x
        a = np.empty((height, width, WIDE), np.float32); a[:] = w[at:at + WIDE]; at += WIDE; part = np.empty_like(a)
        for t in range(9):
            for i in range(inputs):
                np.multiply(edge[t // 3:t // 3 + height, t % 3:t % 3 + width, i, None], k[t, i], out=part); np.add(a, part, out=a)
        if slopes: a = np.where(a > 0, a, a * w[at:at + WIDE]); at += WIDE
        x = a[:, :, :outputs]
    x = x.reshape(height, width, 3, TIMES, TIMES).transpose(0, 3, 1, 4, 2)
    out[...] = (x + rgb.reshape(height, 1, width, 1, 3)).reshape(out.shape); return 0


def net(rgb):
    """rows, columns, 3 colours from 0 to 1. The edge is repeated around it, or the network would darken it."""
    x = np.ascontiguousarray(np.pad(rgb, ((PAD, PAD), (PAD, PAD), (0, 0)), mode='edge'), np.float32); h, w = x.shape[:2]
    out = np.empty((h * TIMES, w * TIMES, 3), np.float32)
    if library()(weights(), x, w, h, out): raise MemoryError('sharpen')
    e = PAD * TIMES; return np.clip(out[e:-e, e:-e], 0, 1)


def near(a):   # each pixel with its eight neighbours
    e = np.pad(a, ((1, 1), (1, 1), (0, 0))); h, w = a.shape[:2]; out = np.zeros_like(a)
    for y in range(3):
        for x in range(3): out += e[y:y + h, x:x + w]
    return out


def far(a):    # blurred by 6 pixels
    for axis in (0, 1):
        n = a.shape[axis]; e = np.pad(a, [(15, 15) if i == axis else (0, 0) for i in range(3)], mode='edge'); out = np.zeros_like(a)
        for i in range(31): out += e[(slice(None),) * axis + (slice(i, i + n),)] * np.float32(FAR[abs(i - 15)] / 65536)
        a = out
    return a


def larger(a):   # one channel or three, 0 to 1, enlarged the ordinary way
    im = Image.fromarray((a * 255 + np.float32(.5)).astype(np.uint8)); return np.asarray(im.resize((im.width * TIMES, im.height * TIMES), Image.BICUBIC)).astype(np.float32) / 255


def sharpen(image):
    """An RGBA picture, four times as large. It needs two empty pixels around what is drawn."""
    f = np.float32; a = np.asarray(image.convert('RGBA')).astype(f) / 255; alpha = a[..., 3:]
    # Invisible pixels get their neighbours' colour, or the network draws a dark rim around the item
    c, weight = a[..., :3] * alpha, alpha.copy()
    for _ in range(12):
        nc, nw = near(c), near(weight); new = weight < f(1e-3)
        c, weight = np.where(new, nc / np.maximum(nw, f(1e-6)), c), np.where(new, (nw > 0).astype(f), weight)
    c = np.where(alpha > f(1e-3), a[..., :3], np.clip(c, 0, 1))
    rgb, shape = net(c), net(np.repeat(alpha, 3, 2))[..., :1]
    rgb = np.clip(rgb + far(larger(c)) - far(rgb), 0, 1)          # the network's edges with the picture's own colours, which it shifts a little
    shape = np.clip((shape - f(.12)) / f(.78), 0, 1) * np.clip(larger(alpha[..., 0])[..., None] * 3 - f(.35), 0, 1)   # nothing far outside the item: no haze
    return Image.fromarray((np.concatenate([rgb, shape], 2) * 255 + f(.5)).astype(np.uint8))


def read_weights(path):
    """A PyTorch file without PyTorch. It is a pickle, so only the three names that a plain list of numbers needs may be loaded."""
    import collections, io, pickle, zipfile
    z = zipfile.ZipFile(path); root = [n for n in z.namelist() if n.endswith('/data.pkl')][0][:-len('data.pkl')]

    class Reader(pickle.Unpickler):
        def find_class(self, module, name):
            if (module, name) == ('collections', 'OrderedDict'): return collections.OrderedDict
            if (module, name) == ('torch', 'FloatStorage'): return 'float'
            if (module, name) == ('torch._utils', '_rebuild_tensor_v2'): return lambda s, start, size, *_: s[start:start + int(np.prod(size))]
            raise pickle.UnpicklingError('not allowed: %s.%s' % (module, name))

        def persistent_load(self, what): return np.frombuffer(z.read(root + 'data/' + what[2]), '<f4')
    d = Reader(io.BytesIO(z.read(root + 'data.pkl'))).load()['params']; out = []
    for l, (_, _, slopes) in enumerate(shapes()): out += [d['body.%d.weight' % (2 * l)], d['body.%d.bias' % (2 * l)]] + ([d['body.%d.weight' % (2 * l + 1)]] if slopes else [])
    return np.concatenate(out).astype('<f2').tobytes()


if __name__ == '__main__':
    if len(sys.argv) != 3 or sys.argv[1] != '--weights': sys.exit(__doc__)
    data = read_weights(sys.argv[2])
    with open(os.path.join(HERE, 'weights.f16'), 'wb') as f: f.write(data)
    print('weights.f16: %d bytes, SHA-256 %s' % (len(data), hashlib.sha256(data).hexdigest()))
