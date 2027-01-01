"""PROJECT BASTION: the first family of modules (prototypes). Each one says what it is for and what in it moves."""
from kit import Mod

T, UP = 'tread', ('x', 90)


def mast():
    """整备架: one suit, one block of floor. It holds the suit by the back and by the shoulders; two heads run up and down beside it."""
    m = Mod('mast', '整备架').part('frame')
    m.box(-8, 0, -8, 8, 2, 8, 'graphite', 2, faces={'top': ('titan', 2, T)})
    m.two(1, 2, -1, 7, 3, 6, 'steel', 3).two(1, 3, -2, 7, 6, -1, 'steel', 2)
    m.box(-4, 2, -8, 4, 44, -5, 'graphite', 2, cut=(16, 14)).box(-2, 8, -5, 2, 40, -4, 'copper', 2, 'quiet')
    m.two(5, 2, -8, 7, 44, -6, 'steel', 3, 'rail')
    m.box(-8, 44, -8, 8, 48, 3, 'silver', 2, cut=(16, 16)).box(-6, 43, -3, 6, 44, 2, 'lamp').two(6, 42, -8, 8, 44, 2, 'titan', 2)
    m.part('yoke', 'frame', (0, 34, -6)).box(-7, 29, -6, 7, 32, -4, 'titan', 3).two(5, 28, -5, 7, 30, 1, 'titan', 3).two(4, 27, -1, 7, 28, 1, 'rubber')
    for s, k in ((1, 'l'), (-1, 'r')):
        m.part('head_' + k, 'frame', (6 * s, 20, -6))
        x = lambda a, b: (min(a * s, b * s), max(a * s, b * s))
        for (a, b), y0, y1, z0, z1, mat, t in (((4, 9), 17, 23, -6, -3, 'silver', 2), ((8, 10), 18, 22, -3, 3, 'silver', 2), ((7, 8), 19, 21, 1, 3, 'copper', 3)):
            c = x(a, b)
            m.box(c[0], y0, z0, c[1], y1, z1, mat, t)
    return m.light((0, 2, 0, 13))


def dock():
    """重型整备位: three wide, four high. The suit hangs in it from above, and both walls carry the service."""
    m = Mod('dock', '重型整备位').part('frame')
    m.box(-24, 0, -8, 24, 4, 16, 'graphite', 2, faces={'top': ('titan', 2, T)}).box(-11, 4, -2, 11, 5, 14, 'steel', 3, faces={'top': ('steel', 2, T)})
    m.box(-24, 4, -8, 24, 60, -5, 'graphite', 1, 'ribs').box(-9, 8, -5, 9, 50, -4, 'mirror', 2, 'pane')
    for s in (1, -1):
        b = lambda x0, y0, z0, x1, y1, z1, *a, **k: m.box(min(x0 * s, x1 * s), y0, z0, max(x0 * s, x1 * s), y1, z1, *a, **k)
        b(14, 4, -8, 24, 60, 6, 'graphite', 2, cut=(12, 16)).box(*((16 if s > 0 else -23), 6, 6), *((23 if s > 0 else -16), 26, 9), 'silver', 2)
        b(16, 27, 6, 23, 52, 9, 'silver', 2, cut=(8, 26)).box(*((15 if s > 0 else -24), 53, 6), *((24 if s > 0 else -15), 60, 8), 'titan', 2)
        b(13, 10, -3, 14, 48, 0, 'copper', 2, 'quiet')
        b(12, 6, 2, 14, 50, 4, 'steel', 3, 'rail')
    m.box(-24, 60, -8, 24, 68, 12, 'silver', 2, cut=(16, 16)).box(-24, 58, 9, 24, 60, 12, 'graphite', 2)
    m.box(-12, 58, 0, 12, 60, 8, 'lamp').box(-14, 57, -2, 14, 60, 0, 'graphite', 2).box(-14, 57, 8, 14, 60, 9, 'graphite', 2)
    m.part('hook', 'frame', (0, 56, 2)).box(-2, 44, -3, 2, 58, -1, 'steel', 3, 'rail').box(-9, 42, -3, 9, 45, 0, 'titan', 3).two(6, 40, -2, 9, 42, 3, 'titan', 3).two(6, 39, 0, 9, 40, 3, 'rubber')
    for s, k in ((1, 'l'), (-1, 'r')):
        b = lambda x0, y0, z0, x1, y1, z1, *a, **q: m.box(min(x0 * s, x1 * s), y0, z0, max(x0 * s, x1 * s), y1, z1, *a, **q)
        m.part('head_' + k, 'frame', (12 * s, 28, 3))
        b(10, 24, 0, 15, 33, 6, 'silver', 2)
        b(8, 26, 1, 10, 31, 5, 'titan', 3)
        b(7, 27, 2, 8, 30, 4, 'copper', 3)
    return m.light((0, 3, .3, 14)).solid((-1, 0, 0), (0, 0, 0), (1, 0, 0))


def arm():
    """机械臂: a turning foot, two links, a wrist, a pair of jaws. Straight up in the file; the pose comes from where the jaws have to be."""
    m = Mod('arm', '机械臂').part('foot')
    m.box(-7, 0, -7, 7, 3, 7, 'graphite', 2).box(-6, 3, -6, 6, 5, 6, 'steel', 2)
    m.part('turret', 'foot', (0, 5, 0)).box(-5, 5, -5, 5, 8, 5, 'titan', 2).two(4, 8, -4, 6, 16, 4, 'silver', 2).box(-4, 8, -3, 4, 12, 3, 'graphite', 2)
    m.part('upper', 'turret', (0, 13, 0)).box(-4, 11, -2, 4, 15, 2, 'graphite', 3).box(-3, 14, -3, 3, 31, 2, 'silver', 2, cut=(8, 9)).box(-2, 15, 2, 2, 30, 3, 'graphite', 2).two(3, 17, -2, 4, 30, 0, 'steel', 3, 'rail')
    m.part('fore', 'upper', (0, 33, 0)).box(-4, 31, -2, 4, 35, 2, 'graphite', 3).box(-2, 34, -2, 2, 50, 2, 'silver', 2, cut=(8, 8)).two(2, 35, -1, 3, 46, 1, 'copper', 2, 'quiet')
    m.part('wrist', 'fore', (0, 51, 0)).box(-3, 49, -2, 3, 53, 2, 'titan', 2).box(-2, 53, -2, 2, 55, 2, 'graphite', 3)
    m.part('tool', 'wrist', (0, 55, 0)).box(-4, 55, -2, 4, 57, 2, 'steel', 3)
    m.part('jaw_l', 'tool', (3, 57, 0)).box(2, 57, -1, 4, 62, 1, 'silver', 2).box(1, 60, -1, 2, 62, 1, 'copper', 3)
    m.part('jaw_r', 'tool', (-3, 57, 0)).box(-4, 57, -1, -2, 62, 1, 'silver', 2).box(-2, 60, -1, -1, 62, 1, 'copper', 3)
    return m


def pylon(h=6, name='pylon', foot=True):
    """承力柱: two blocks wide, h high: a graphite core, silver plates that do not touch each other, a foot that spreads the load."""
    H = h * 16
    m = Mod(name, '承力柱').part('frame')
    a = 12 if foot else 0                                        # without a foot it goes on top of another one
    if foot: m.box(-16, 0, -10, 16, 6, 10, 'graphite', 2, cut=(16, 8)).box(-14, 6, -8, 14, 12, 8, 'graphite', 1)
    m.box(-10, a, -6, 10, H, 6, 'graphite', 2, cut=(20, 16)).two(10, a, -7, 14, H, 7, 'titan', 2, cut=(14, 32))
    for k, y in enumerate(range(a + 2, H - 12, 32)):
        t = min(y + 30, H - 4)
        m.box(-8, y, 6, 8, t, 8, 'silver', 2, cut=(16, 30)).box(-8, y, -8, 8, t, -6, 'silver', 2, cut=(16, 30))
    m.two(14, a, -2, 15, H, 2, 'copper', 2, 'quiet')
    return m


def haunch(name='haunch'):
    """斜撑: the knee of a frame. Its corner (0, 0) is where the middle of the post meets the underside of the beam; it looks to +x."""
    m = Mod(name, '斜撑').part('frame')
    c = (23, -15, 0)
    s = ('z', 45, c)
    m.box(c[0] - 20, c[1] - 5, -5, c[0] + 20, c[1] + 5, 5, 'graphite', 2, cut=(20, 10), spin=s)
    m.box(c[0] - 15, c[1] - 8, -4, c[0] + 15, c[1] - 5, 4, 'silver', 2, cut=(15, 8), spin=s)
    m.box(8, -36, -6, 14, -20, 6, 'titan', 2).box(30, -4, -6, 46, 0, 6, 'titan', 2)
    return m


def rafter(n=8, name='rafter'):
    """梁: an I-beam n blocks long, along x, with ribs; lamps in its lower flange."""
    L = n * 8
    m = Mod(name, '主梁').part('frame')
    m.box(-L, 13, -7, L, 16, 7, 'graphite', 2, cut=(32, 14)).box(-L, 0, -7, L, 3, 7, 'graphite', 2, cut=(32, 14)).box(-L, 3, -2, L, 13, 2, 'titan', 1, cut=(16, 10))
    for x in range(-L, L + 1, 16):
        a = max(-L, x - 1); b = min(L, x + 1)
        m.box(a, 3, -6, b, 13, 6, 'graphite', 3)
    return m


def lampbar(n=2, name='lampbar'):
    """工业照明: a trough with a lamp, hung under a beam or a ceiling (its top is at 16)."""
    L = n * 8
    m = Mod(name, '照明条').part('frame')
    m.box(-L, 14, -4, L, 16, 4, 'graphite', 2).two(L - 2, 12, -4, L, 14, 4, 'graphite', 2).box(-L + 2, 12, -4, L - 2, 14, -3, 'graphite', 2).box(-L + 2, 12, 3, L - 2, 14, 4, 'graphite', 2)
    m.box(-L + 2, 12, -3, L - 2, 13, 3, 'lamp')
    return m.light(*[(x + .5 - n / 2, .5, 0, 15) for x in range(n)])


def gantry(n=11, name='gantry'):
    """桥式吊车: a bridge n blocks wide that runs along the hall; the trolley runs across it, the mast comes down, the cradle takes a suit."""
    L = n * 8
    m = Mod(name, '桥式吊车').part('bridge')
    for z in (-14, 8):
        m.box(-L, 0, z, L, 10, z + 6, 'silver', 2, cut=(32, 10)).box(-L, 10, z - 0, L, 12, z + 6, 'steel', 3, 'rail').box(-L, -2, z + 1, L, 0, z + 5, 'graphite', 2, cut=(32, 4))
    m.two(L - 12, -4, -18, L, 8, 18, 'graphite', 2, cut=(12, 18)).two(L - 10, -8, -16, L - 2, -4, -8, 'steel', 3).two(L - 10, -8, 8, L - 2, -4, 16, 'steel', 3)
    m.part('trolley', 'bridge', (0, 12, 0)).box(-14, 12, -15, 14, 16, 15, 'titan', 2, cut=(14, 15)).box(-9, 16, -8, 9, 24, 8, 'graphite', 2).two(9, 16, -6, 12, 22, 6, 'copper', 2, 'slit').box(-6, 4, -6, 6, 12, 6, 'graphite', 1)
    m.part('mast1', 'trolley', (0, 4, 0)).box(-5, -14, -5, 5, 22, 5, 'titan', 2, cut=(10, 12))
    m.part('mast2', 'mast1', (0, -14, 0)).box(-4, -32, -4, 4, 2, 4, 'silver', 2, cut=(8, 17))
    m.part('mast3', 'mast2', (0, -32, 0)).box(-3, -50, -3, 3, -16, 3, 'steel', 3, 'rail')
    m.part('cradle', 'mast3', (0, -50, 0)).box(-12, -54, -5, 12, -50, 3, 'graphite', 2).two(9, -58, -4, 12, -54, 2, 'titan', 3).two(7, -59, -2, 12, -58, 2, 'rubber').box(-3, -74, -6, 3, -50, -4, 'titan', 2).box(-5, -74, -6, 5, -70, -4, 'copper', 2)
    return m


def gate(w=7, h=5, name='gate'):
    """分段舱门: h leaves, each one block high; they rise one behind the other. Two guides, no leaf ever comes down on somebody."""
    L = w * 8
    m = Mod(name, '分段舱门').part('frame')
    m.two(L, 0, -12, L + 16, h * 16 + 12, 12, 'graphite', 2, cut=(16, 16)).two(L + 3, 4, 12, L + 13, h * 16 + 8, 15, 'silver', 2, cut=(10, 32)).two(L - 1, 0, -5, L, h * 16, 5, 'steel', 3, 'rail')
    m.box(-L, h * 16, -12, L, h * 16 + 16, 12, 'graphite', 2, cut=(16, 16)).box(-L + 4, h * 16 + 3, 12, L - 4, h * 16 + 13, 15, 'silver', 2, cut=(w * 8, 10))
    for k in range(h):
        y = k * 16
        m.part('leaf%d' % k, 'frame', (0, y, 0))
        z = -2 + 0 * k
        m.box(-L, y, z - 2, L, y + 16, z + 2, 'silver', 2, cut=(w * 16 / 3, 16)).box(-L, y + 6, z + 2, L, y + 11, z + 4, 'titan', 2, cut=(w * 16 / 3, 5)).box(-L, y + 6, z - 4, L, y + 11, z - 2, 'titan', 2, cut=(w * 16 / 3, 5))
        if k == 0:
            m.box(-L, y, z + 2, L, y + 3, z + 4, 'sign', 2, 'warn').box(-L, y, z - 4, L, y + 3, z - 2, 'sign', 2, 'warn')
    return m


def table():
    """全息指挥台: a round of eight sides, one block high, with a dark field; what it shows stands on it."""
    m = Mod('table', '全息指挥台').part('frame')
    for k in range(4):
        s = ('y', 45 * k, (0, 0, 0)) if k else None
        m.box(-9, 0, -20, 9, 3, 20, 'graphite', 2, cut=(18, 20), spin=s)
        m.box(-7, 3, -13, 7, 9, 13, 'titan', 1, spin=s)
        m.box(-10, 9, -24, 10, 13 - k * .02, 24, 'silver', 2, cut=(20, 24), spin=s)
        m.box(-7.5, 13 - k * .02, -18, 7.5, 14 - k * .02, 18, 'graphite', 2, cut=(15, 18), spin=s)
    for k in range(4):
        m.box(-6.5, 14 - k * .02, -15.5, 6.5, 14.4 - k * .02, 15.5, 'mirror', 2, 'pane', spin=('y', 45 * k, (0, 0, 0)) if k else None)
    return m.light((0, 1.2, 0, 7))


def railstraight(n=1, name='rail'):
    """吊轨: n blocks along z, its top at 16 (it hangs from the ceiling or from beams)."""
    L = n * 8
    m = Mod(name, '吊轨').part('frame')
    m.box(-3, 12, -L, 3, 14, L, 'graphite', 2, cut=(6, 16)).two(3, 8, -L, 5, 14, L, 'titan', 2, cut=(8, 16)).two(1, 8, -L, 3, 9, L, 'steel', 3, 'rail').box(-1, 11, -L, 1, 12, L, 'copper', 2, 'quiet')
    for z in range(-L, L, 16):
        m.box(-6, 14, z + 5, 6, 16, z + 11, 'graphite', 2)
    return m


def trolley():
    """吊车: it hangs in the rail and carries a suit by the shoulders, or a case."""
    m = Mod('trolley', '吊车').part('car').box(-4, 2, -7, 4, 7, 7, 'silver', 2).two(1, 7, -5, 2, 10, -3, 'steel', 3).two(1, 7, 3, 2, 10, 5, 'steel', 3)
    m.part('mast', 'car', (0, 2, 0)).box(-2, -12, -2, 2, 4, 2, 'steel', 3, 'rail')
    m.part('yoke', 'mast', (0, -12, 0)).box(-9, -15, -2, 9, -12, 2, 'titan', 3).two(6, -18, -2, 9, -15, 2, 'titan', 3).two(4, -19, -2, 9, -18, 2, 'rubber')
    return m


def shelf(name='shelf'):
    """格架: one cell, two high: a suit or two cases. Cells that stand together are one store."""
    m = Mod(name, '格架').part('frame')
    m.two(6, 0, 5, 8, 32, 8, 'graphite', 2, cut=(4, 16)).two(6, 0, -8, 8, 32, -5, 'graphite', 2, cut=(4, 16))
    m.box(-8, 0, -8, 8, 2, 8, 'titan', 2, cut=(16, 16), faces={'top': ('graphite', 2, 'grate')}).box(-8, 30, 5, 8, 32, 8, 'titan', 2).box(-6, 2, -8, 6, 30, -7, 'graphite', 1, 'ribs').box(-6, 29, -4, 6, 30, 4, 'lamp')
    return m.light((0, 1.5, 0, 9))


def case():
    """周转箱: what small things lie in."""
    m = Mod('case', '周转箱').part('case').box(-6, 0, -6, 6, 9, 7, 'silver', 2).box(-5, 3, 7, 5, 7, 8, 'mirror', 3, 'pane').two(6, 4, -3, 7, 6, 3, 'graphite', 3).box(-6, 9, -6, 6, 11, 7, 'titan', 2)
    return m


def stacker(h=7, name='stacker'):
    """堆垛机: two masts on a floor rail; the table between them runs up and down and its fork reaches into the cells on both sides (+z, -z)."""
    H = h * 16
    m = Mod(name, '堆垛机').part('car')
    m.box(-22, 2, -7, 22, 8, 7, 'silver', 2, cut=(22, 14)).two(16, 0, -5, 21, 2, 5, 'steel', 3).two(15, 8, -4, 21, H, 4, 'silver', 2, cut=(8, 24)).two(14, 8, -2, 15, H, 2, 'steel', 3, 'rail').box(-21, H, -5, 21, H + 5, 5, 'graphite', 2, cut=(21, 10)).two(21, 10, -5, 25, 26, 5, 'graphite', 2)
    m.part('lift', 'car', (0, 10, 0)).box(-14, 8, -7, 14, 11, 7, 'titan', 2, cut=(14, 14)).two(12, 11, -6, 14, 24, 6, 'graphite', 2).two(13, 24, -6, 14, 44, -4, 'graphite', 2)
    m.part('fork', 'lift', (0, 11, 0)).box(-7, 11, -7, 7, 12, 7, 'steel', 3, 'rail').box(-5, 12, -6, 5, 13, 6, 'rubber')
    return m


def slab(h=5, name='slab'):
    """相干壁: one half of a pair. Outside silver, inside absorber, and the one line of light in the gap between its two leaves. It looks to +x."""
    H = h * 16
    m = Mod(name, '相干壁').part('frame')
    m.box(-7, 0, -23, 5, 4, 23, 'graphite', 2, cut=(12, 23))
    for z0, z1 in ((-22, -1), (1, 22)):
        m.box(-5, 4, z0, -1, H, z1, 'silver', 2, cut=(21, 32)).box(-1, 4, z0 + 1, 3, H - 2, z1 - 1, 'mirror', 2, 'pane')
    m.box(-4, 4, -1, 0, H - 4, 1, 'void', 2).box(0, 10, -.5, 1, H - 10, .5, 'phase')
    m.box(-6, H, -23, 4, H + 3, 23, 'graphite', 2, cut=(12, 23)).box(3, 4, -14, 4, 7, 14, 'copper', 2, 'quiet').box(3, H - 6, -14, 4, H - 3, 14, 'copper', 2, 'quiet')
    return m.light((.6, 2.2, 0, 11))


def arch(name='arch'):
    """着装门: one walks through. Each jamb hides four pairs of carriers; each pair puts on what passes at its height. It looks along z, both ways."""
    m = Mod(name, '着装门').part('frame')
    m.two(25, 0, -8, 40, 58, 8, 'graphite', 2, cut=(15, 16)).two(40, 2, -6, 44, 50, 6, 'titan', 2, cut=(12, 24))
    for z0, z1 in ((8, 11), (-11, -8)):
        for y0, y1 in ((3, 20), (22, 39), (41, 56)):
            m.two(27, y0, z0, 39, y1, z1, 'silver', 2, cut=(12, 17))
    m.two(20, 44, -8, 34, 62, 8, 'graphite', 2, spin=('z', 45, (30, 52, 0)), cut=(14, 18))
    m.box(-28, 58, -8, 28, 72, 8, 'graphite', 2, cut=(14, 14)).box(-24, 61, 8, 24, 70, 11, 'silver', 2, cut=(24, 9)).box(-24, 61, -11, 24, 70, -8, 'silver', 2, cut=(24, 9)).box(-16, 57, -3, 16, 58, 3, 'lamp')
    m.box(-25, 0, -8, 25, 1, 8, 'titan', 2, T).two(24, 1, -5, 25, 46, -3, 'steel', 3, 'rail').two(24, 1, 3, 25, 46, 5, 'steel', 3, 'rail').two(24, 4, -2, 25, 44, 2, 'void', 2)
    for k, y in enumerate((8, 18, 29, 40)):
        for s, c in ((1, 'l'), (-1, 'r')):
            b = lambda x0, y0, z0, x1, y1, z1, *a, **q: m.box(min(x0 * s, x1 * s), y0, z0, max(x0 * s, x1 * s), y1, z1, *a, **q)
            m.part('hand%d_%s' % (k, c), 'frame', (24 * s, y, 0))
            b(22, y - 3, -6, 25, y + 3, 6, 'silver', 2)
            b(20, y - 2, -3, 22, y + 2, 3, 'titan', 3)
            b(19, y - 1, -2, 20, y + 1, 2, 'copper', 3)
    return m.light((0, 3.2, 0, 14))


def sled(name='sled'):
    """抽屉架: one block of wall, three high, two deep. The suit stands in it sideways; the front runs out on two rails and brings it along."""
    m = Mod(name, '抽屉架').part('frame')
    m.two(7, 0, -24, 8, 48, 7, 'graphite', 1).box(-7, 46, -24, 7, 48, 7, 'graphite', 1).box(-7, 0, -24, 7, 1, 7, 'graphite', 1).box(-7, 1, -24, 7, 46, -23, 'graphite', 1, 'ribs')
    m.part('sled', 'frame').two(5, 1, -22, 7, 3, 6, 'steel', 3, 'rail').box(-5, 1, -22, 5, 2, 6, 'titan', 2, T)
    m.box(-7, 1, 5, 7, 46, 8, 'silver', 2, cut=(14, 45)).box(-4, 24, 8, 4, 40, 8.5, 'mirror', 3, 'pane').box(-5, 15, 8, 5, 17, 10, 'graphite', 3).box(-3, 4, 8, 3, 5, 9, 'copper', 3)
    m.box(-6, 2, -22, -4, 44, -4, 'graphite', 2, cut=(9, 14)).box(-4, 30, -16, 0, 33, -14, 'titan', 3).box(-4, 30, -11, 0, 33, -9, 'titan', 3).box(-4, 16, -15, -3, 26, -10, 'copper', 2)
    return m


def drawer(name='drawer'):
    """工具抽屉: one block: three flat drawers."""
    m = Mod(name, '工具抽屉').part('frame').box(-8, 0, -8, 8, 16, 6, 'graphite', 2)
    for k in range(3):
        y = 1 + k * 5
        m.part('tray%d' % k, 'frame').box(-7, y, -7, 7, y + 4, 8, 'silver', 2, 'quiet').box(-4, y + 2, 8, 4, y + 3, 9, 'graphite', 3)
    return m


def rack(name='rack'):
    """工具架（立式）: one block wide, two high. The tool stands upright in a cup and two jaws hold it by the middle; they let go when it is taken."""
    m = Mod(name, '工具架').part('frame')
    m.box(-8, 0, -8, 8, 32, -6, 'graphite', 2, cut=(16, 16)).box(-7, 1, -6, 7, 31, -5, 'titan', 2, cut=(14, 15)).box(-8, 0, -6, 8, 3, 3, 'graphite', 2, faces={'top': ('titan', 2)}).two(3, 3, -4, 5, 5, 2, 'steel', 3).box(-8, 30, -6, 8, 32, 2, 'silver', 2).box(-6, 29, -4, 6, 30, 1, 'lamp')
    for s, c in ((1, 'l'), (-1, 'r')):
        b = lambda x0, y0, z0, x1, y1, z1, *a: m.box(min(x0 * s, x1 * s), y0, z0, max(x0 * s, x1 * s), y1, z1, *a)
        m.part('jaw_' + c, 'frame', (4 * s, 14, -5))
        b(4, 12, -5, 7, 16, -3, 'titan', 3)
        b(5, 12, -3, 7, 16, 3, 'silver', 2)
        b(4, 13, 0, 5, 15, 2, 'copper', 3)
    return m.light((0, 1.6, .4, 13))


def cradle(name='cradle'):
    """工具架（卧式）: two blocks wide, one high: for what is long. It lies in two forks, its side to the room."""
    m = Mod(name, '卧式工具架').part('frame')
    m.box(-16, 0, -8, 16, 16, -6, 'graphite', 2, cut=(16, 16)).box(-15, 1, -6, 15, 14, -5, 'titan', 2, cut=(15, 13)).box(-16, 14, -6, 16, 16, 1, 'silver', 2, cut=(16, 7)).box(-12, 13, -4, 12, 14, 0, 'lamp')
    for s in (1, -1):
        x = lambda a, b: (min(a * s, b * s), max(a * s, b * s))
        for (a, b), y0, y1, z0, z1, mat in (((6, 9), 2, 6, -5, 3, 'silver'), ((6, 9), 6, 8, 1, 3, 'silver'), ((6, 9), 6, 7, -3, 1, 'rubber')):
            c = x(a, b); m.box(c[0], y0, z0, c[1], y1, z1, mat, 2)
    return m.light((-.5, .6, .4, 12), (.5, .6, .4, 12))


def dais(name='dais'):
    """部署平台: five wide, eight sides, one low step. Four slots in it: what the arms come out of."""
    m = Mod(name, '部署平台').part('frame')
    for k in range(4):
        s = ('y', 45 * k, (0, 0, 0)) if k else None
        m.box(-16.5, 0, -40, 16.5, 4 - k * .02, 40, 'graphite', 2, cut=(16, 20), spin=s, faces={'top': ('titan', 2, T)})
        m.box(-12.5, 4 - k * .02, -30, 12.5, 7 - k * .02, 30, 'silver', 2, cut=(25, 15), spin=s)
        m.box(-10, 7 - k * .02, -24, 10, 7.4 - k * .02, 24, 'graphite', 2, T, spin=s)
    m.box(-7, 7.4, -7, 7, 8, 7, 'steel', 3, T)
    return m


def panel(w=1, h=1, name=None, mat='silver', look='plate'):
    """装甲板: a wall of w x h blocks, a hand thick; it stands before any wall."""
    m = Mod(name or 'panel%dx%d' % (w, h), '装甲板').part('frame')
    W, H = w * 8, h * 16
    m.box(-W, 0, -8, W, H, -5, 'graphite', 1).box(-W + 1, 1, -5, W - 1, H - 1, -3, mat, 2, look, cut=(w * 16 if w < 3 else w * 8, 16 if h < 3 else H / 2))
    return m


def busbar(n=4, name='busbar'):
    """母线: three copper bars in a tray, along z: where the power comes in."""
    L = n * 8
    m = Mod(name, '母线').part('frame').box(-7, 0, -L, 7, 1, L, 'graphite', 2, cut=(14, 16)).two(6, 1, -L, 7, 4, L, 'graphite', 2, cut=(4, 16))
    for x in (-4, -1, 2):
        m.box(x, 2, -L, x + 2, 4, L, 'copper', 2, 'quiet')
    for z in range(-L + 6, L, 16):
        m.box(-5, 1, z, 5, 2, z + 4, 'rubber', 3)
    return m


ALL = [mast, dock, arm, lambda: pylon(6), lambda: pylon(5, 'shaft', False), haunch, rafter, lambda: rafter(3, 'rafter3'), lampbar, gantry, gate, table, railstraight, lambda: railstraight(4, 'rail4'), trolley, shelf, case,
       stacker, slab, arch, sled, drawer, rack, cradle, dais, panel, lambda: panel(3, 3), lambda: panel(1, 3), lambda: panel(2, 2), busbar, lambda: lampbar(4, 'lampbar4')]

if __name__ == '__main__':
    import sys, time
    from concurrent.futures import ThreadPoolExecutor
    from kit import build
    t, ask = time.time(), sys.argv[1:]
    made = [m for m in (f() for f in ALL) if not ask or m.a.name in ask]
    with ThreadPoolExecutor(4) as x:
        for r in x.map(build, made):
            print('%-10s %3d parts %4d faces %9s %6d bytes' % (r['name'], r['parts'], r['quads'], r['tex'], r['bytes']))
    print('%.0f s' % (time.time() - t))
