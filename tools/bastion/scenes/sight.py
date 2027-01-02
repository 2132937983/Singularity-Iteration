"""
PROJECT LATTICE: the same moment of the same base twice: as it is, and in the lattice. The building is the flagship of the mod, the picture goes through the shader of the mod, and all lines are
drawn by its own classes (AheadInk, Ink). The numbers in the words are made up for the picture; it is no picture of the game.   python3 tools/bastion/scenes/sight.py [hall] [dock] [walk]
"""
from plans import *

s = building('bastion_flagship', 1280, 720, suits=False)
p = s.p
sizes = {k: v['w'] for k, v in p['bays'].items()}
bays = []
for m in p['modules']:
    if m[0] in ('cradle', 'dock'):
        a = math.radians(45 * m[4]); w = sizes[m[0]] / 2; bays.append((m[0], (m[1] + w, m[2] + .45, m[3] + w), 45 * m[4]))
AWAY = 7                                                          # whose suit is on its way home
for i, (k, at, yaw) in enumerate(bays):
    if i != AWAY: s.suit(SUITS[i % 3], at, yaw)
SKY = [m for m in p['modules'] if m[0] == 'sky']; GONE = .42
DOORS = [m for m in p['modules'] if m[0] in ('door', 'gate')]
LIFT = next(m for m in p['modules'] if m[0] == 'landing'); DECK = 4.3
boxes = []


def box(m, w, h, d, y=0, keep=1, stop=0):
    boxes.append([m[1], m[2] + y, m[3], m[1] + w, m[2] + y + h, m[3] + d, keep, stop])


for m in p['modules']:                                            # what the client knows by name: it keeps its colours
    if m[0] in ('cradle', 'dock', 'magazine'): box(m, sizes[m[0]], 3, sizes[m[0]])
    if m[0] == 'landing': box(m, 3, 1, 3)
home = bays[AWAY]; yaw = math.radians(home[2]); foot = home[1]
mouth = [foot[0] + 1.6 * math.sin(yaw), foot[1] + 1.3, foot[2] + 1.6 * math.cos(yaw)]
he = [-2.2, 20.6, -15.5]
way = [he, [-1.0, 17.8, -19.0], mouth, foot]
rise = lambda q, d=.9: [q[0], q[1] + d, q[2]]


def suit(i, words, **k):
    kind, at, yaw = bays[i]
    return dict(at=at, turn=yaw, lo=[-.52, 0, -.34], hi=[.52, 1.95, .34], words=words, **k)


def mid(m): c = p['mids']['%s/%d' % (m[0], m[4])]; return [m[1] + c[0], m[2], m[3] + c[1]], c[2]


def moment(name, eye, at, fov, marks, ahead):
    """One moment, twice."""
    for sight in (None, dict(front=1e6, known=boxes, marks=marks, ahead=ahead)):
        l = []
        s.suit(SUITS[AWAY % 3], he, 200, into=l)
        f = s.shot(name + ('_lattice' if sight else ''), eye, at, fov, things=l)
        f['leaves'] = [dict(k=m[0], at=mid(m)[0], yaw=mid(m)[1], open=GONE if m[0] == 'sky' else 0) for m in SKY + DOORS]
        c, turn = mid(LIFT); f['parts'] = [dict(k='landing', at=[c[0], DECK - 1, c[2]], yaw=turn, only='move_p')]
        if sight: f['sight'] = sight


c, _ = mid(LIFT); top = mid(SKY[1])[0]
deck = dict(deck=[[c[0] - 2.21, DECK - .5, c[2] - 1.92], [c[0] + 2.21, DECK, c[2] + 1.92]], up=9 - DECK)
sky = [dict(leaves=m, gone=GONE, opens=True) for m in SKY]
back = dict(way=[rise(he)] + [rise(q) for q in way[1:]], stands=[*foot, -home[2]])
word = lambda at, words, **k: dict(at=at, lo=[-.1, 0, -.1], hi=[.1, .1, .1], crowd=1, words=words, **k)
dais = next(m for m in p['modules'] if m[0] == 'dais'); d = mid(dais)[0]
s.machine('mio_icif:block/producer/block_armory', [d[0] - .5, d[1] + 1, d[2] - .5]); boxes.append([d[0] - .5, d[1] + 1, d[2] - .5, d[0] + .5, d[1] + 2, d[2] + .5, 1, 0])
armory = dict(at=[d[0], d[1] + 1, d[2]], lo=[-.5, 0, -.5], hi=[.5, 1, .5], charge=.62, words=['武装库', '62M / 100M EU', '进电 2,048 EU/t', '正在整备 3 件 · 还要 42 秒'])
own = dict(at=he, turn=200, lo=[-.5, 0, -.5], hi=[.5, 2, .5], words=['僚机 · 纳米', '返航 · 6 秒'])

if __name__ == '__main__':
    want = sys.argv[1:] or ['hall', 'dock']
    if 'hall' in want:
        moment('sight_hall', [-.6, 2.62, -1.6], [.3, 9.6, -20], 94,
            [armory, own, suit(0, ['量子套装', '待命']), suit(1, ['纳米套装', '正在整备 · 42 秒'], charge=.7), suit(2, ['日蚀套装', '待命']), suit(3, ['量子套装', '待命']), suit(6, ['量子套装', '待命']),
             word([top[0], top[1], top[2] + 3], ['天门', '2 秒后打开']), word([c[0], 9, c[2]], ['升降台', '3 秒后到'])], sky + [deck, back])
    if 'dock' in want:
        moment('sight_dock', [-1.5, 15.1, -16.6], [6.6, 15.6, -21.6], 76,
            [dict(own, on=1, words=['僚机 · 纳米', '返航 · 6 秒', '电量 41%', '完整度 63%', '[F] 召回到武装库']), word([top[0], top[1], top[2] + 3], ['天门', '2 秒后打开'])], sky + [back])
    print(s.draw('sight'))
