"""The network for the item pictures: the C code and numpy get the same bits, and a made-up picture gets four times as large and stays what it is. No game content."""
import os
import sys
import unittest

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'tools', 'sharpen'))
import sharpen


def bottle():
    """12 x 14 pixels, two of them empty all around: red below, grey above, half transparent at the rim."""
    a = np.zeros((14, 12, 4), np.uint8); a[2:12, 2:10] = (120, 120, 130, 128); a[3:11, 3:9] = (90, 90, 100, 255); a[6:11, 3:9] = (200, 20, 20, 255)
    return Image.fromarray(a)


class Sharpen(unittest.TestCase):
    def test_c_and_numpy_agree(self):
        c = sharpen.library(); self.assertIsNot(c, sharpen.plain, 'no clang, so there is nothing to compare')
        x = np.random.default_rng(1).random((5, 7, 3), np.float32); a, b = (np.empty((20, 28, 3), np.float32) for _ in range(2))
        self.assertEqual((c(sharpen.weights(), x, 7, 5, a), sharpen.plain(sharpen.weights(), x, 7, 5, b)), (0, 0))
        self.assertEqual(a.tobytes(), b.tobytes())

    def test_picture(self):
        small = bottle(); large = sharpen.sharpen(small); self.assertEqual((large.mode, large.size), ('RGBA', (48, 56)))
        a = np.asarray(large).astype(int); self.assertEqual(a[:4].max(initial=0, where=[[[False] * 3 + [True]]]), 0)   # nothing far outside the item
        self.assertEqual(a[20:40, 16:32, 3].min(), 255)
        red, grey = a[30:40, 16:32, :3].mean((0, 1)), a[16:20, 16:32, :3].mean((0, 1))
        self.assertLess(abs(red - (200, 20, 20)).max(), 12); self.assertLess(abs(grey - (90, 90, 100)).max(), 25)
        self.assertGreater(a[a[..., 3] > 0][:, :3].max(1).min(), 40)   # no dark rim

    def test_damaged_weights(self):
        right, sharpen.SHA256, sharpen._weights = sharpen.SHA256, '0' * 64, None
        try:
            with self.assertRaisesRegex(SystemExit, 'damaged'): sharpen.weights()
        finally: sharpen.SHA256 = right


if __name__ == '__main__': unittest.main()
