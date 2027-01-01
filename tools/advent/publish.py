#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Puts the lab into a folder that needs no server: build/advent/demo. The frames are asked from the running lab (sh tools/advent/run.sh) once and
kept as files; the films come from build/advent/film. Usage: python3 tools/advent/publish.py"""
import base64, concurrent.futures as cf, json, pathlib, re, shutil, sys, urllib.parse, urllib.request
sys.path.insert(0, str(pathlib.Path(__file__).parent))
import catalogue
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2]
HERE, PAGE, OUT, LAB = pathlib.Path(__file__).resolve().parent, ROOT / 'tools/advent/page', ROOT / 'build/advent/demo', 'http://127.0.0.1:8463'
BASE = dict(formation='FLIGHT', tempo='STANDARD', scene='stand', seed='1', detail='2', amount='1', rate='1')
CALLS = [      # title, what is special about it, sky, the call
    ('白弧 · 坠落拦截', '动力先到，稳住下坠', 'day', dict(suit='quantum', formation='INTERCEPT', scene='fall', tempo='FULL')),
    ('白弧 · 飞行急转', '零件跟着改道', 'day', dict(suit='quantum', formation='ESCORT', scene='turn')),
    ('白弧 · 量子相位', '几个位置收成一个', 'day', dict(suit='quantum', formation='PHASE', tempo='FULL')),
    ('白弧 · 环绕', '绕身一周后落位', 'day', dict(suit='quantum', formation='ORBIT', tempo='FULL')),
    ('白弧 · 从架上装', '站在武装库前', 'day', dict(suit='quantum', formation='RACK', scene='rack', tempo='FULL')),
    ('白弧 · 紧急', '不到一秒', 'day', dict(suit='quantum', formation='EMERGENCY', scene='dodge', tempo='EMERGENCY', rate='2')),
    ('墨脉 · 重构', '从骨架上逐格长出', 'day', dict(suit='nano', formation='GROW', tempo='FULL')),
    ('墨脉 · 奔跑中', '不用停下', 'day', dict(suit='nano', formation='FLIGHT', scene='run')),
    ('墨脉 · 狭窄空间', '不绕大圈', 'day', dict(suit='nano', formation='CLOSE', scene='close')),
    ('日蚀 · 从一点展开', '全部零件收在一点里', 'day', dict(suit='apex', formation='UNFOLD', tempo='FULL')),
    ('日蚀 · 飞行中', '从背后追上', 'day', dict(suit='apex', formation='ESCORT', scene='fly')),
    ('换装 · 墨脉换白弧', '旧甲到最后一刻才离身', 'day', dict(suit='quantum', old='nano', formation='ORBIT')),
]

STILLS = {'suits': 1390, 'hands': 680, 'family': 40, 'wake': 60}      # the picture of a film before it runs


def get(path, **q):
    with urllib.request.urlopen(LAB + path + ('?' + urllib.parse.urlencode(q) if q else '')) as r:
        return r.read()


def swap(text, *pairs):
    for a, b in pairs:
        assert text.count(a) == 1, (text.count(a), a)
        text = text.replace(a, b)
    return text


def players():
    """The three viewers of the lab, each a function of its canvas. They keep their own copy of the drawing code, for its light is set by who draws."""
    read = lambda f: (PAGE / f).read_text(encoding='utf-8')
    base, host = read('engine.js') + read('body.js'), "document.getElementById('view')"
    unwheel = lambda t: re.sub(r"canvas\.addEventListener\('wheel'.*", '', t)      # the wheel moves the page
    suit = swap(unwheel(read('lab.js').split('/** A film:')[0]), (host, 'host'), ("fetch('/frames?' + q)", 'host.clip(Q.clip)'),
                ('if (window.still || !D) return;', 'if (!host.seen || !D) return;'), ('window.onDraw?.(t)', 'api.onTime?.(t / (D.end + 26), t / 20, !paused)'))
    suit += """gl.setPixelRatio(Math.min(2, devicePixelRatio)); const plain = { ...Q }, api = {
  play(i, c) { Object.assign(Q, plain, c.q, { clip: i }); sky(c.sky); paused = false; ask(); }, hold() { paused = !paused; return paused; }, eye() { first = !first; return first; },
  pace(v) { speed = v; }, at(k) { paused = true; t = k * (D.end + 26); } }; return api;"""
    hand = swap(read('hand.js').split('/** cells:')[0], (host, 'host'), ("fetch('/hand?' + new URLSearchParams(Q))", 'host.load(Q.name)'), ("image('textures/item/handheld/' + name + '.png')", 'image(host.skin(name))'),
                ('lightMesh.renderOrder = 9;', 'lightMesh.visible = false;'), ('if (V.still || !D) return;', 'if (!host.seen || !D) return;'), ("$('time').value = t / (D.frames.length / D.rate);", ''), ('const $ = i => document.getElementById(i);', ''))
    a, b = hand.index('const lightReady ='), hand.index('const EDGE =')      # the light of the weapons needs the server; the films show it
    hand = hand[:a] + 'const lightReady = Promise.resolve();\n' + hand[b:] + """requestAnimationFrame(tick); let drag = null; canvas.addEventListener('pointerdown', e => { drag = [e.clientX, e.clientY]; canvas.setPointerCapture(e.pointerId); });
canvas.addEventListener('pointermove', e => { if (!drag) return; V.a -= (e.clientX - drag[0]) * .008; V.e = clamp(V.e + (e.clientY - drag[1]) * .008, -1.4, 1.4); drag = [e.clientX, e.clientY]; }); for (const k of ['pointerup', 'pointercancel']) canvas.addEventListener(k, () => { drag = null; });
return { show(name) { t = 0; return ask({ name }); }, view(m) { V.mode = m; }, reach(d) { V.d = d; } };"""
    parts = "const canvas = host, gl = new THREE.WebGLRenderer({ canvas, antialias: true }), scene = new THREE.Scene(), cam = new THREE.PerspectiveCamera(34, 1, .05, 90);\n" + (HERE / 'demo/parts.js').read_text(encoding='utf-8')
    return '// Made by tools/advent/publish.py\n' + '\n'.join(f'function {n}Player(host) {{\n{base}\n{t}\n}}' for n, t in (('suit', suit), ('hand', hand), ('parts', parts)))


def main():
    shutil.rmtree(OUT, ignore_errors=True)
    for d in ('clips', 'hands', 'films'): (OUT / d).mkdir(parents=True)
    (OUT / 'suits.js').write_bytes(get('/data/suits.js'))
    (OUT / 'players.js').write_text(players(), encoding='utf-8')
    titles, known = catalogue.names(), catalogue.rows()
    things = [dict(id=r[1], title='滚筒刷' if r[1] == 'item_painter' else titles[r[1]], group=r[0], role=r[3], how=r[4], moves=r[5], looks=r[6]) for r in known]

    def call(i): (OUT / f'clips/{i}.json').write_text(json.dumps(base64.b64encode(get('/frames', **{**BASE, **CALLS[i][3]})).decode()), encoding='utf-8')

    def thing(r):
        skin = base64.b64encode((catalogue.ASSETS / f'textures/item/handheld/{r[1]}.png').read_bytes()).decode()
        return r[0], r[1], dict(skin='data:image/png;base64,' + skin, hand=json.loads(get('/hand', name=r[1], scene=r[2], side='right', draw=0, look=0, rate=30)))

    with cf.ThreadPoolExecutor(4) as pool:
        list(pool.map(call, range(len(CALLS))))
        made = list(pool.map(thing, known))
    groups = list(dict.fromkeys(r[0] for r in known))
    for i, g in enumerate(groups): (OUT / f'hands/{i}.json').write_text(json.dumps({n: d for of, n, d in made if of == g}, separators=(',', ':')), encoding='utf-8')
    for name, still in STILLS.items():
        film = ROOT / 'build/advent/film'
        shutil.copy(film / f'{name}.mp4', OUT / 'films')
        picture = sorted((film / name).iterdir())[still]
        Image.open(picture).convert('RGB').save(OUT / f'films/{name}.jpg', quality=88)
    (OUT / 'things.json').write_text('[\n' + ',\n'.join(json.dumps(t, ensure_ascii=False) for t in things) + '\n]\n', encoding='utf-8')
    (OUT / 'calls.json').write_text('[\n' + ',\n'.join(json.dumps(dict(title=c[0], note=c[1], sky=c[2], q=c[3]), ensure_ascii=False) for c in CALLS) + '\n]\n', encoding='utf-8')
    shutil.copy(HERE / 'demo/index.html', OUT / 'index.html')
    files = [f for f in OUT.rglob('*') if f.is_file()]
    print(len(files), 'files,', sum(f.stat().st_size for f in files) // 1024, 'KiB in', OUT)


if __name__ == '__main__':
    main()
