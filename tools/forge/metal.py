"""Metal in pixels. Two texels to a pixel of the block (32 x 32 to a face): the big shapes keep the 16 grid, the seams, lips and
rivets use the half step. A sheet of metal is not a flat colour and not a smooth ramp: it is a few clean steps of light that run
across it at a slant, a bright upper edge where it is cut, a dark lower one, and a neighbour that catches the light a little differently.
"""
import numpy as np

D = 2   # texels per pixel


def rgb(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def ramp(s):
    return [rgb(c) for c in s.split()]


# nine steps of each material: 0 the gap between two parts, 4-5 the sheet itself, 8 the glint
MAT = {
    'iron':     ramp('5C666A 8E989C B9C2C5 C8D0D3 D6DDDF E4E9EA EEF2F2 F6F8F8 FFFFFF'),   # refined iron: the sheet of the basic hull
    'steel':    ramp('30383F 505B64 6F7B85 8B97A0 A4AFB7 B9C3C9 CAD3D8 DCE3E7 F1F5F7'),   # rolled steel: colder, harder contrast
    'alloy':    ramp('525C66 808D98 B2BEC7 C4CFD6 D4DDE3 E2E9EE EDF2F6 F5F8FB FFFFFF'),   # advanced alloy: a cold, clean silver
    'titanium': ramp('2F333B 4C525D 6A717D 878E9A A0A7B2 B4BAC3 C5CAD1 D7DBE0 EEF0F3'),
    'graphite': ramp('0B0D0F 15181B 1F2427 2A3034 363D42 444C52 565F66 6E787F 8F999F'),   # cast and burnt-in parts
    'copper':   ramp('3B1A0E 63301A 8A4726 A95C32 C27243 D58A5A E3A477 F0C29D FBE3CC'),
    'brass':    ramp('3A2C10 5F4A1C 836829 A28438 BA9C4B CDB267 DCC687 EADAA9 F8F0D2'),
    'red':      ramp('3A0709 5E0C10 8A1519 A92024 C42C2C D43A36 E4574E F08A80 FBD0C8'),   # the enamel of the energy crystals' tier
    # what the cables are made of, low voltage to superconducting (the terminals of boxes and transformers; iron is 'steel'), and what some cells look like
    'tin':      ramp('2E322B 4A5045 6C7365 8A9281 A3AB98 BCC4B0 D3DAC8 E6EBDD F7FAF2'),
    'gold':     ramp('3A2A04 634806 92690A BD8A10 DFA81A F2C230 FAD95A FEEB92 FFFAD8'),
    'fibre':    ramp('16263A 24405F 35608C 4A82B8 66A0D4 86B9E4 A9D0F0 CDE5F8 EFF8FE'),
    'super':    ramp('1C0A3A 34146A 4E1F9C 6B30CC 8A4CF0 A470FF BE98FF DAC4FF F5EEFF'),
    'teal':     ramp('062A2C 0C4648 14686A 1E8C8C 30B0AC 54CCC4 86E0D8 B8F0EA E8FCFA'),
    'sky':      ramp('081C34 0C3460 1050A0 1470DC 1C90FF 4CB0FF 86CCFF BCE4FF EEF8FF'),
    'orange':   ramp('3A1602 662A04 964006 C45A08 E87808 FF9420 FFB45C FFD49C FFF0DA'),
    'oak':      ramp('24170B 3B2712 523719 684821 7C592B 8F6A37 A27D47 B6935D CFB184'),
    'bronze':   ramp('361B0A 5B3013 7F461D 9E5B27 B57034 C78548 D79D65 E7BC8D F6DEC0'),
    'brick':    ramp('1D110D 33201A 4B3027 624135 775144 8A6253 9E7667 B79286 D3B7AD'),
    'plain':    ramp('262626 3A3A3A 585858 7C7C7C A0A0A0 C2C2C2 DCDCDC F0F0F0 FFFFFF'),   # what the goods in it give their colour
    'clear':    ramp('8C8C8C A0A0A0 B2B2B2 C4C4C4 D4D4D4 E2E2E2 EEEEEE F8F8F8 FFFFFF'),   # the same for what is fluid
    'glass':    ramp('0D1316 141C20 1C262B 263238 334147 46565D 64767D 90A2A8 CFDADD'),
}


class Sheet:
    def __init__(self, w, h, fill=None):
        self.w, self.h = w, h
        self.a = np.zeros((h, w, 4), np.uint8)
        if fill is not None:
            self.rect(0, 0, w, h, fill)

    @staticmethod
    def col(c, k=None):
        if isinstance(c, tuple) and isinstance(c[0], str):
            return MAT[c[0]][max(0, min(8, c[1]))]
        if isinstance(c, str):
            return MAT[c][k] if c in MAT else rgb(c)
        return c if k is None else MAT[c][k]

    def copy(self):
        o = Sheet(self.w, self.h); o.a = self.a.copy(); return o

    def sub(self, x0, y0, x1, y1):
        o = Sheet(x1 - x0, y1 - y0); o.a = self.a[y0:y1, x0:x1].copy(); return o

    def put(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.a[y, x] = (*self.col(c), 255)
        return self

    def rect(self, x0, y0, x1, y1, c):
        self.a[max(0, y0):max(0, y1), max(0, x0):max(0, x1)] = (*self.col(c), 255)
        return self

    def clear(self, x0, y0, x1, y1):
        self.a[y0:y1, x0:x1] = 0
        return self

    def paste(self, o, x, y):
        m = o.a[..., 3] > 0
        self.a[y:y + o.h, x:x + o.w][m] = o.a[m]
        return self

    # ---- a sheet of metal ---------------------------------------------------------------------------------------------
    def plate(self, x0, y0, x1, y1, m, base=5, tilt=0.0, edge=1, lip=True, gloss=1, run=(1.0, .62)):
        """A sheet between the seams: one slanted step of light, a cut edge that shines above and left. tilt moves the step (0..1), so that
        no two sheets answer the light alike."""
        w, h = x1 - x0, y1 - y0
        R = MAT[m]
        span = w * run[0] + h * run[1]
        for y in range(h):
            for x in range(w):
                t = (x * run[0] + y * run[1]) / span
                k = base + (1 if t < .30 + tilt * .2 else 0)
                self.put(x0 + x, y0 + y, R[max(0, min(8, k))])
        if edge:
            self.bevel(x0, y0, x1, y1, m, base, lip)
        return self

    def bevel(self, x0, y0, x1, y1, m, base=5, lip=True):
        R = MAT[m]
        for x in range(x0, x1):
            self.put(x, y0, R[min(8, base + 2)]); self.put(x, y1 - 1, R[max(0, base - 2)])
        for y in range(y0, y1):
            self.put(x0, y, R[min(8, base + 2 if y < (y0 + y1) // 2 else base + 1)]); self.put(x1 - 1, y, R[max(0, base - 2 if y > (y0 + y1) // 2 else base - 1)])
        if lip:
            self.put(x0, y0, R[8]); self.put(x1 - 1, y0, R[base]); self.put(x0, y1 - 1, R[base - 1]); self.put(x1 - 1, y1 - 1, R[max(0, base - 3)])
        return self

    def seam_h(self, x0, x1, y, m, base=5):
        R = MAT[m]
        for x in range(x0, x1):
            self.put(x, y, R[base - 3]); self.put(x, y + 1, R[min(8, base + 2)])
        return self

    def seam_v(self, x, y0, y1, m, base=5):
        R = MAT[m]
        for y in range(y0, y1):
            self.put(x, y, R[base - 3]); self.put(x + 1, y, R[min(8, base + 2)])
        return self

    def rivet(self, x, y, m, base=5):
        """A flush rivet, two texels: lit above, a shadow under it."""
        R = MAT[m]
        self.put(x, y, R[base - 2]).put(x + 1, y, R[base - 3]).put(x, y + 1, R[base - 3]).put(x + 1, y + 1, R[max(0, base - 4)])
        return self

    def image(self, k=1):
        from PIL import Image
        im = Image.fromarray(self.a)
        return im.resize((self.w * k, self.h * k), 0) if k > 1 else im
