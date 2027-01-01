# SPDX-License-Identifier: Apache-2.0
"""How things are held. first: where the grip is for the eye (x right, y up, z back, sixteenths of a block; then the turn in degrees a b c);
arm: the turn of the arm with the grip, degrees; wrist: how the thing lies in the fist for those who look on. See common.advent.hand.Hold."""
from kit import T


def hold(hands=1, scale=.6, scale3=.75, first=(), arm=None, wrist=None, look=0, steady=False, fm=(), am=(), wm=(), palm=None, frm=None, other=None, lets_go=False, em=(), twist=(), strikes=False, stance=()):
    o = {'hands': hands, 'scale': scale, 'scale3': scale3, 'first': list(first)}
    if arm:
        o['arm'] = list(arm)
    if wrist:
        o['wrist'] = list(wrist)
    if look:
        o['look'] = look
    if steady:
        o['steady'] = True
    if strikes:
        o['strikes'] = True
    if lets_go:
        o['letsGo'] = True
    for k, v in (('palm', palm), ('from', frm), ('other', other)):
        if v:
            o[k] = list(v)
    for k, v in (('firstMoves', fm), ('armMoves', am), ('wristMoves', wm), ('eyeMoves', em), ('twist', twist), ('stance', stance)):
        if v:
            o[k] = list(v)
    return o


# the shoulder of the grip goes back, the other one ahead, more so at work and while it is aimed
STANCE = [T('ready', 'b', 24), T('aim', 'b', 10), T('work', 'b', 8)]


def motor(scale=.62, mass=1., tremble=.10, first=(7.8, -7.0, -10.5, 4, 8, -4), **kw):
    """Drill and saw: both hands on it, at ease across the body, its end to the side of the other hand; at work it is pushed ahead and trembles by its own motor."""
    kw.setdefault('stance', STANCE)
    return hold(2, scale, .8, first, (-48, -26, 0), (30, 22, 0), .35, True,
                [T('work', 'z', -3.2), T('work', 'x', -1.6), T('work', 'y', 1.1), T('work', 'b', 4), T('load', 'z', -1.1),
                 T('time', 'x', tremble, e='sine', w='work') | {'by': 'spin', 'k': tremble}, T('spin', 'y', tremble * .8, e='sine', w='load')],
                [T('work', 'a', -26), T('load', 'a', -4), T('spin', 'a', .7, e='sine', w='load')], [T('work', 'b', -48), T('work', 'a', -18)], **kw)


def haft(scale=.62, first=(9.2, -8.2, -11.5, 62, 0, 0), wrist=(68, 0, 0), **kw):
    """A tool on a haft, in one fist: a blow comes down before the eye and goes on past what it hits; for the others the game swings the arm."""
    kw.setdefault('em', [T('swing', 'x', -3.4, e='strike'), T('swing', 'y', 2.4, e='strike'), T('swing', 'z', -6, e='strike'), T('swing', 'a', -74, e='strike'),
                         T('swing', 'a', -12, e='through'), T('swing', 'y', -2.2, e='through'), T('swing', 'b', 10, e='strike')])
    return hold(1, scale, .8, first, None, wrist, **kw)


def blade(scale=.62, scale3=.8, first=(9.2, -7.4, -11.5, 56, 4, -66), wrist=(62, 0, 0), reach=1., **kw):
    """A sword: the blow goes across from its own side to the other, the next one comes back. The edge leads, the body turns with it."""
    f, c = 'swing', 'cross'
    return hold(1, scale, scale3, first, None, wrist,
                fm=[T(c, 'c', 138, e='strike')],
                em=[T(f, 'x', -7 * reach, e='whip'), T(f, 'x', -2.5, e='strike'), T(f, 'y', 3.2, e='strike'), T(f, 'z', -3, e='strike'),
                    T(c, 'x', 4.5 * reach, e='whip'), T(c, 'x', -6, e='strike'), T(c, 'y', 3, e='strike'), T(c, 'z', -3, e='strike'),
                    T(f, 'a', -18, e='strike'), T(f, 'c', 58, e='whip'), T(f, 'c', 14, e='strike'), T(c, 'a', -18, e='strike'), T(c, 'c', -72, e='whip'), T(c, 'c', 10, e='strike')],
                am=[T(f, 'a', -84, e='strike'), T(f, 'b', -56, e='whip'), T(f, 'a', 12, e='through'),
                    T(c, 'a', -88, e='strike'), T(c, 'b', 52, e='whip'), T(c, 'b', -10, e='strike')],
                wm=[T(f, 'a', -50, e='strike'), T(f, 'c', -82, e='strike'), T(c, 'a', -50, e='strike'), T(c, 'c', 82, e='strike')],
                twist=[T(f, 'b', -24, e='whip'), T(c, 'b', 20, e='whip')], strikes=True, **kw)


def turnkey(**kw):
    """A small tool that is set on and turned: one stroke for each use."""
    return hold(1, .62, .8, (8.6, -7.4, -11, 46, 6, 0), None, (58, 0, 0),
                fm=[T('snap', 'z', -2.5, e='bump'), T('snap', 'a', -34, e='bump'), T('snap', 'c', 24, e='bump')], **kw)


def gun(hands=2, scale=.56, scale3=.72, mass=1., push=None, first=(7.0, -6.0, -9.5, 0, 2.5, 0), **kw):
    """Long arms: across the chest, the muzzle low and to the side of the other hand; to the shoulder when they fire; the shot drives them back into it: by push, for most by their weight."""
    kw.setdefault('stance', STANCE)
    push = min(mass, 1.4) if push is None else push
    return hold(hands, scale, scale3, first, (-52, -28, 0), (24, 12, 0), .5, True,
                [T('kick', 'z', 1.3 * push), T('kick', 'y', .45 * push), T('kick', 'a', 4.5 * push), T('kick', 'c', -1.5 * min(1, push)), T('aim', 'x', -.5), T('aim', 'y', .25)],
                [T('aim', 'a', -38), T('kick', 'a', -8 * push)], [T('aim', 'b', -40), T('aim', 'a', -24)], **kw)


def scanner(hands=1, scale=.62, first=(6.6, -6.2, -10.5, 32, 4, 0), **kw):
    """An instrument that is read: its face to the eye, raised a little while it measures."""
    return hold(hands, scale, .7, first, (-46, -12, 0), (30, 0, 0), .3, True,
                [T('snap', 'y', .7, e='bump'), T('snap', 'z', .8, e='bump'), T('use', 'y', .7), T('use', 'z', .8)], [T('use', 'a', -12), T('snap', 'a', -12, e='bump')], **kw)


def reader(hands=1, scale=.62, first=(6.4, -6.0, -10, 50, 8, 0), fm=(), **kw):
    """A flat instrument in the palm: its face (+y) to the eye; a stroke brings it nearer."""
    return hold(hands, scale, .62, first, (-58, -16, 0), (36, 0, 0), .25, True,
                [T('snap', 'y', .9, e='bump'), T('snap', 'z', .6, e='bump'), T('use', 'y', .9), T('use', 'z', .6), *fm], [T('use', 'a', -10), T('snap', 'a', -10, e='bump')], **{'palm': (0, -2.9, .8), **kw})


def case(scale=.7, **kw):
    """A box that hangs from its handle."""
    return hold(1, scale, .8, (7.4, -2.6, -12.5, 6, 52, 0), None, (90, 0, 0), frm=(1.15, -.5, -.5), **kw)


def card(**kw):
    return hold(1, .6, .6, (7.4, -5.6, -11, 42, 12, 0), None, (20, 0, 0), palm=(0, -1.6, 1.6), fm=[T('snap', 'z', -2.4, e='bump'), T('snap', 'a', -12, e='bump')], **kw)
