#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
"""Inspect the game's actual baked armour quads and base textures, without launching Minecraft.

Python 3.10+, numpy, Pillow, moderngl, offscreen OpenGL 3.3. No assets from outside this project.
python tools/atelier/preview.py quick nano --yaw 26 --pitch 8
python tools/atelier/preview.py all --out ../proof
python tools/atelier/preview.py deployment # optional back-hardware cycle
python tools/atelier/preview.py turntable  # optional animated WebP, diffuse only
python tools/atelier/preview.py icons      # writes proof/icons, never alters game resources
python tools/atelier/preview.py fit        # separate body-volume diagnostics, not catalogue plates

Orthographic catalogue views, nearest UV sampling, diffuse studio lights. No glow or field pass.
Angles in the plates are measured from the front towards the wearer's left. World coordinates
are in model pixels, +Y down and front -Z. Save the framebuffer with row zero at the top.
"""
from __future__ import annotations
import argparse
import json
import math
from functools import lru_cache
from pathlib import Path

import panel_state
import moderngl as gl
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageEnhance

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'src/main/resources/assets/mio_icif'
MODELS = ASSETS / 'armor_models'
TEX = ASSETS / 'textures/models/armor'
NAMES = {'nano': 'NANOSUIT', 'quantum': 'QUANTUM', 'advanced': 'ADVANCED QUANTUM'}
CORES = {'solar1': 'solar_array_1', 'solar2': 'solar_array_2', 'solar': 'solar_array_3', 'propulsion': 'propulsion', 'gravity': 'graviton'}
SLOTS = {'head': 'helmet', 'chest': 'chestplate', 'legs': 'leggings', 'feet': 'boots'}
PIVOT = dict(body=(0, 0, 0), head=(0, 0, 0), right_arm=(-5, 2, 0), left_arm=(5, 2, 0),
             right_leg=(-1.9, 12, 0), left_leg=(1.9, 12, 0))
ZERO = (0, 0, 0)
# Snapshot the local angles at steady state from FlightPoseRules (radians). No visual FX.
# Flight = full wing at level look, no bank; brake = full flare. Ignore tiny hand tremors.
POSES = {
    'stand': (ZERO, (.017, -.125, 0), (.084, .11, .205), (-.06, -.12, -.205),
              (-.05, .084, .121), (.04, -.099, -.11)),
    'idle': (ZERO, ZERO, ZERO, ZERO, ZERO, ZERO),
    'combat': ((.06, .21, 0), (-.1, -.38, 0), (-1.55, -.16, .12),
               (-.69, .32, -.25), (.19, .14, .13), (-.28, -.12, -.14)),
    'flight': ((-.06, 0, 0), (-1.25, 0, 0), (.38, .14, .16),
               (.38, -.14, -.16), (.11, 0, .04), (-.04, 0, -.04)),
    'brake': ((-.08, 0, 0), (.30, 0, 0), (-1.18, -.20, .40),
              (-1.18, .20, -.40), (-.62, .10, .22), (-.36, -.08, -.20)),
    'slam': ((.18, -.32, .08), (-.46, .28, 0), (-1.42, -.20, .18),
             (.68, .20, -.72), (.28, 0, .14), (-.68, 0, -.18)),
    'land': ((.52, -.36, .08), (-.64, .36, -.06), (-.46, -.18, .12),
             (.58, .24, -.96), (.44, .16, .26), (-.38, -.14, -.24)),
}
LEG_OFFSETS = {'flight': (ZERO, (0, -.4, -.35)), 'brake': ((0, -1.35, -1.85), (0, -.45, -.75)),
               'slam': ((0, -.2, .6), (0, -2.3, -2.1)), 'land': ((-.65, -3.35, 2.05), (.65, -3.55, -2.75))}
BODY_DEGREES = {'flight': (90, 0), 'brake': (-18.5, 0), 'slam': (62, 9)}


def rotation(x=0., y=0., z=0.):
    """Rz Ry Rx, as in WingmanRig.flatten and ModelPart.translateAndRotate."""
    a, b, c = math.cos(x), math.cos(y), math.cos(z)
    u, v, w = math.sin(x), math.sin(y), math.sin(z)
    return np.array([[c*b, c*v*u-w*a, c*v*a+w*u], [w*b, w*v*u+c*a, w*v*a-c*u], [-v, b*u, b*a]])


def rig(pose):
    pitch, bank = np.deg2rad(BODY_DEGREES.get(pose, (0, 0)))
    root = rotation(pitch) @ rotation(z=bank)
    waist = np.array([0, 12, 0])
    out = {}
    for (bone, pivot), angles in zip(PIVOT.items(), POSES[pose], strict=True):
        m = rotation(*angles)
        if bone == 'body':
            m = root @ m
            at = root @ waist - m @ waist
        elif bone.endswith('_leg'):
            offset = LEG_OFFSETS.get(pose, (ZERO, ZERO))[bone == 'left_leg']
            at, m = root @ np.add(pivot, offset), root @ m
        else:
            parent, pivot0 = out['body']
            at, m = pivot0 + parent @ pivot, parent @ m
        out[bone] = (m, at)
    return out


@lru_cache(None)
def load(path):
    return json.loads(path.read_text(encoding='utf-8'))


def piece(tier, slot):
    name = SLOTS[slot]
    if tier == 'nano':
        return 'nano_' + name
    if tier == 'advanced':
        return 'quantum_apex_' + name
    return 'quantum_' + name


def batch(quads):
    """Each quad has four XYZUV vertices and one normal. Retain the game's diagonal 0→2."""
    if not quads:
        return np.empty((0, 8), np.float32)
    a = np.empty((len(quads), 4, 8), np.float32)
    a[:, :, :5] = np.array([q['v'] for q in quads]).reshape(-1, 4, 5)
    a[:, :, 5:] = np.array([q['n'] for q in quads])[:, None]
    return a.reshape(-1, 8)


def transform(v, m, offset):
    v[:, :3] = v[:, :3] @ m.T + offset
    v[:, 5:] = v[:, 5:] @ m.T


def keyframe(channel, time):
    if not isinstance(channel, dict):
        return channel
    def vector(entry):
        return entry.get('post', entry.get('pre')) if isinstance(entry, dict) else entry
    pairs = sorted((float(k), vector(v)) for k, v in channel.items())
    times, rows = zip(*pairs)
    return [np.interp(time, times, values) for values in zip(*rows)]


def hinges(faces, s, motion):
    clips = load(ASSETS / 'animations/quantum_armor.animation.json')['animations']
    action, time = motion or ('sustain', 0)
    clip = clips['animation.quantum.mach4_' + action]['bones']
    bones = load(ASSETS / 'geo/quantum_armor.geo.json')['minecraft:geometry'][0]['bones']
    name = {'halo': 'armorHead_float', 'wing': 'armorBody_float'}.get(s['kind'], 'module_mach_pod_' + s['id'])
    if name not in clip:
        return
    b = clip[name]
    x, y, z = next(t['pivot'] for t in bones if t['name'] == name)
    pv = np.array([x, 24-y, z])
    m = rotation(math.radians(keyframe(b.get('rotation', ZERO), time)[0]))
    pos = np.multiply(keyframe(b.get('position', ZERO), time), (1, -1, 1))
    if action == 'boost' and time < .25:
        u = time/.25
        blend = u*u*(3-2*u)
        pos *= blend
        m = rotation(math.radians(keyframe(b.get('rotation', ZERO), time)[0]*blend))
    transform(faces, m, pv - m @ pv + pos)


@lru_cache(24)
def suit(tier, pose, core, motion=None, loadout=(), travel=0., combo=True):
    bones = rig(pose)
    groups = []
    extra = {}
    opened = (pose == 'flight' or motion is not None) and core != 'gravity'
    if core == 'units':
        loadout=panel_state.example(tier)
    if tier != 'nano' and (opened or core):
        mounts = load(MODELS / 'quantum_mounts.json')
        for s in mounts['segments']:
            if (s['kind'] == 'frame_core' and s['id'] == CORES.get(core)) or (
                    opened and s['moving']):
                extra.setdefault((s['slot'], s['part']), []).append((s, mounts['parts'][s['name']]))
    for slot in SLOTS:
        name = piece(tier, slot)
        obj = load(MODELS / (name + '.json'))
        for bone, quads in panel_state.assemble(obj,loadout,travel,combo).items():
            if not quads:
                continue
            dynamic = extra.get((slot, bone), ())
            moving = {tuple(q['v']) for s, qs in dynamic if s['moving'] for q in qs}
            retained = [q for q in quads if tuple(q['v']) not in moving]
            if len(retained) + len(moving) != len(quads):
                raise ValueError(f'{name}/{bone}: stowed and moving face sets disagree')
            chunks = [batch(retained)]
            for s, qs in dynamic:
                segment = batch(qs)
                if s['moving']:
                    hinges(segment, s, motion)
                chunks.append(segment)
            part = bone.replace('_hand', '_arm')
            verts = np.concatenate(chunks)
            transform(verts, *bones[part])
            groups.append((name.replace('quantum_apex_', 'quantum_'), part, verts))
    if tier == 'nano' and core and core.startswith('solar'):
        panel = 'solar_array_1' if core.startswith('solar1') else 'solar_array_2'
        item = load(MODELS / 'attachments' / (panel + '_nano_helmet.json'))
        for s in item['segments']:
            if s.get('emissive'):
                continue
            verts = batch(s['quads'])
            anim = s.get('anim')
            if anim and anim['type'] == 'deploy':
                axis = np.array(anim['axis'])
                x, y, z = axis / np.linalg.norm(axis)
                skew = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]])
                angle = math.radians(anim['closed'] if core.endswith('_closed') else anim['open'])
                m = np.eye(3) + math.sin(angle)*skew + (1-math.cos(angle))*skew@skew
                pivot = np.array(anim['pivot'])
                transform(verts, m, pivot-m@pivot)
            transform(verts, *bones[s['part']])
            groups.append((Path(item['texture']).stem, s['part'], verts))
    return groups


# Deferred shading keeps the base texture untouched; screen-space ambient occlusion is optional.
VERT = """#version 330
in vec3 pos, normal;
in vec2 uv;
uniform vec2 scale, offset;
uniform bool perspective;
out vec2 st;
out vec3 n, p;
void main() {
    if (perspective)
        gl_Position = vec4(pos.xy * scale, pos.z * 1.002 - 0.32, pos.z);
    else
        gl_Position = vec4(pos.xy * scale + offset, pos.z / 64., 1.);
    st = uv;
    n = normal;
    p = pos;
}
"""
FRAG = """#version 330
uniform sampler2D atlas;
in vec2 st;
in vec3 n, p;
layout(location = 0) out vec4 color;
layout(location = 1) out vec4 normal;
layout(location = 2) out vec4 position;
void main() {
    vec4 texel = texture(atlas, st);
    if (texel.a < .1) discard;
    color = vec4(texel.rgb, 1.);
    normal = vec4(normalize(n), 1.);
    position = vec4(p, 1.);
}
"""
FULLSCREEN = """#version 330
void main() {
    vec2 corner = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
    gl_Position = vec4(corner * 2. - 1., 0., 1.);
}
"""
LIGHT = """#version 330
uniform sampler2D colors, normals, positions;
uniform float pixels;
uniform bool basic, diagnostic;
out vec4 outColor;
void main() {
    ivec2 q = ivec2(gl_FragCoord.xy);
    vec4 color = texelFetch(colors, q, 0);
    if (color.a < .5) discard;
    if (diagnostic && color.r > .999 && color.g < .03 && color.b > .84 && color.b < .85) {
        outColor = vec4(1.,color.g,1.,1.);
        return;
    }
    vec3 n = normalize(texelFetch(normals, q, 0).xyz);
    vec3 p = texelFetch(positions, q, 0).xyz;
    float key = max(0., dot(n, normalize(vec3(-.52,-.78,-.68))));
    float fill = max(0., dot(n, normalize(vec3(.86,-.32,-.26))));
    float rim = max(0., dot(n, normalize(vec3(.34,-.65,.82))));
    float occ = 0.;
    if (!basic) {
        vec2 dir = vec2(.8, .6);
        ivec2 wh = textureSize(positions, 0);
        for (int i = 0; i < 24; ++i) {
            dir = mat2(-.73737, .67549, -.67549, -.73737) * dir;
            float r = (float(i)+1.) / 24.;
            ivec2 t = q + ivec2(round(dir * (1.+pixels*1.65*r*r)));
            vec4 other = texelFetch(positions, clamp(t,ivec2(0),wh-1),0);
            vec3 d = other.xyz - p;
            occ += other.w * max(0., dot(n,d) - .015) / max(length(d), .01)
                   * (1. - smoothstep(.25,2.9,length(d)));
        }
    }
    float shade = .69 + .45*key + .26*fill + .21*rim;
    vec3 rgb = color.rgb * shade * (1.-clamp(occ*.048,0.,.38));
    // Preserve texture contrast above the display shoulder, including ivory tops read at grazing angles.
    vec3 shoulder = max(rgb - .79, vec3(0.));
    rgb -= shoulder - .21*(1. - exp(-shoulder/.21));
    outColor = vec4(rgb,1.);
}
"""



def view_matrix(yaw, pitch):
    y, x = np.deg2rad([yaw, pitch])
    return rotation(x) @ rotation(y=y)


def first_person(left=False):
    # PlayerRenderer.renderHand, right empty hand at rest. Camera space is X right, Y and Z down/away.
    a = rotation(y=math.pi/4)
    b = rotation(z=math.radians(120)) @ rotation(math.radians(200)) @ rotation(y=-math.radians(135))
    flip = np.diag([1, -1, -1])
    move = [.64, -.6, -.72] + a @ ([-1, 3.6, 3.5] + b @ [5.6, 0, 0])
    # SuitHandRenderer zeroes xRot, keeping the arm's vanilla idle roll about the shoulder.
    model = flip @ a @ b
    roll = rotation(z=.1)
    pivot = np.array(PIVOT['right_arm'])
    m, t = model @ roll, flip @ move * 16 + model @ (pivot - roll @ pivot)
    if left:
        mirror = np.diag([-1, 1, 1])
        return mirror @ m @ mirror, mirror @ t
    return m, t



def mannequin(pose, body):
    """Vanilla skin box support test. HumanoidModel.setupAnim sets both shoulder pivots to y=2."""
    slim = body.startswith('alex')
    outer = body.endswith('outer')
    for bone, (m, t) in rig(pose).items():
        if bone == 'head':
            center, radius = [0, -4, 0], [4, 4, 4]
        elif bone == 'body':
            center, radius = [0, 6, 0], [4, 6, 2]
        elif bone.endswith('_arm'):
            center = [(-1 if bone == 'right_arm' else 1)*(.5 if slim else 1), 4, 0]
            radius = [1.5 if slim else 2, 6, 2]
        else:
            center, radius = [0, 6, 0], [2, 6, 2]
        if outer:
            radius = np.add(radius, .5 if bone == 'head' else .25)
        box = np.zeros((6, 4, 8), np.float32)
        for i in range(6):
            axis, side = i//2, 2*(i%2)-1
            box[i, :, 5+axis] = side
            box[i, :, axis] = side
            box[i, :, (axis+1)%3] = [-1, 1, 1, -1]
            box[i, :, (axis+2)%3] = [-1, -1, 1, 1]
        verts = box.reshape(-1, 8)
        verts[:, :3] = center + verts[:, :3]*radius
        transform(verts, m, t)
        yield 'diagnostic' + str(list(PIVOT).index(bone)), bone, verts


class Studio:
    def __init__(self, basic=False):
        c = self.ctx = gl.create_standalone_context(require=330)
        self.base = c.program(vertex_shader=VERT, fragment_shader=FRAG)
        self.shading = c.program(vertex_shader=FULLSCREEN, fragment_shader=LIGHT)
        for i, name in enumerate(('colors', 'normals', 'positions')):
            self.shading[name] = i
        self.shading['basic'] = basic
        self.post = c.vertex_array(self.shading, [])

    @lru_cache(None)
    def texture(self, name):
        if name.startswith('diagnostic'):
            return self.ctx.texture((1, 1), 4, bytes((255, int(name[-1]), 216, 255)))
        with Image.open(TEX / (name + '.png')) as src:
            tx = self.ctx.texture(src.size, 4, src.convert('RGBA').tobytes())
        tx.filter = gl.NEAREST, gl.NEAREST
        tx.repeat_x = tx.repeat_y = False
        return tx

    def render(self, tier, size=(600, 860), yaw=28, pitch=8, part='full', pose='idle', core=None,
               span=None, origin=None, aa=2, diagnostic=None, icon=False, motion=None, outfit=None, loadout=(), travel=0., combo=True, geometry=None):
        c = self.ctx
        w, h = dims = tuple(i*aa for i in size)
        fp = part in ('hand', 'left_hand')
        m, t = first_person(part == 'left_hand') if fp else (view_matrix(yaw, pitch), ZERO)
        meshes = {}
        if geometry is None and outfit is None:
            geometry = suit(tier, 'idle' if fp else pose, core, motion, loadout, travel, combo)
        elif geometry is None:
            geometry = []
            for slot, family in zip(SLOTS.values(), outfit, strict=True):
                loadout = suit(family, pose, core if slot == 'chestplate' else None)
                geometry.extend(group for group in loadout if group[0].endswith('_' + slot))
        if diagnostic:
            geometry = list(mannequin(pose, diagnostic)) + geometry
        for name, bone, src in geometry:
            if part in SLOTS.values() and not name.endswith('_' + part):
                continue
            if part == 'left_hand' and bone != 'left_arm':
                continue
            if (part in ('arm', 'hand') and bone != 'right_arm') or (part == 'head' and bone != 'head'):
                continue
            if part in ('chest', 'back') and bone.endswith('_leg'):
                continue
            verts = src.copy()
            if icon and part == 'chestplate' and bone.endswith('_arm'):
                sign = 1 if bone == 'left_arm' else -1
                pivot = np.array(PIVOT[bone])
                tilt = rotation(x=.04, z=-sign*.176)
                transform(verts, tilt, pivot - tilt@pivot)
            if icon and part in ('leggings', 'boots') and bone.endswith('_leg'):
                # Separate the pair at icon scale, keeping each boot or leg rigid.
                sign = 1 if bone == 'left_leg' else -1
                pivot = np.array(PIVOT[bone])
                tilt = rotation(y=-sign*.17, z=-sign*(.185 if part == 'leggings' else .064))
                shift = sign * (.35 if part == 'leggings' else 1.05)
                transform(verts, tilt, pivot - tilt@pivot + [shift, 0, 0])
            transform(verts, m, t)
            meshes.setdefault(name, []).append(verts)
        xyz = np.concatenate([v[:, :3] for vs in meshes.values() for v in vs])
        low, high = xyz.min(axis=0), xyz.max(axis=0)
        midpoint = (high+low)*.5
        if part in ('chest', 'back'):
            midpoint = m @ (0, 5, 0)
            span = span or 16.
        if origin is not None:
            midpoint = m @ origin
        scale = h/span if span else .89*min(w/(high[0]-low[0]), h/(high[1]-low[1]))
        if fp:
            scale = h*.5 / math.tan(math.radians(35))
        step = (2*scale/w, 2*scale/h)
        self.base['scale'] = step
        self.base['offset'] = tuple(-midpoint[:2] * step)
        self.base['perspective'] = fp
        gbuf = [c.texture(dims, 4, dtype=d) for d in ('f1', 'f2', 'f2')]
        depth = c.depth_renderbuffer(dims)
        buf = c.framebuffer(gbuf, depth)
        buf.use()
        buf.clear()
        c.enable_only(gl.DEPTH_TEST)
        for name, vs in meshes.items():
            self.texture(name).use(0)
            vertices = np.concatenate(vs).reshape(-1, 4, 8)[:, [0, 1, 2, 2, 3, 0]]
            vb = c.buffer(vertices.tobytes())
            va = c.vertex_array(self.base, [(vb, '3f 2f 3f', 'pos', 'uv', 'normal')])
            va.render()
            va.release()
            vb.release()
        target = c.renderbuffer(dims, 4)
        result = c.framebuffer([target])
        result.use()
        result.clear()
        c.disable(gl.DEPTH_TEST)
        self.shading['diagnostic'] = diagnostic is not None
        self.shading['pixels'] = scale if not fp else scale/14
        for i, tex in enumerate(gbuf):
            tex.use(i)
        self.post.render(vertices=3)
        out = Image.frombytes('RGBA', dims, result.read(components=4))
        if diagnostic:
            raw = np.asarray(out).view(np.uint32).reshape(h, w)
            # Record pre-resize sample coverage. A visible sleeve is a review prompt, not proof of a bug.
            covered = np.count_nonzero(raw)
            ids = raw[(raw & 0xffff00ff) == 0xffff00ff]
            counts = np.bincount(((ids >> 8) & 255).astype(int))
            detail = {part: int(n) for part, n in zip(PIVOT, counts) if n}
            exposed = sum(detail.values())
            print(f'{tier} {pose} {yaw:g}deg {pitch:g}deg {diagnostic}: {exposed}/{covered} exposed samples '
                  f'({100*exposed/max(covered, 1):.3f}%) {detail}')
        for obj in (result, target, buf, depth, *gbuf):
            obj.release()
        return out.resize(size, Image.Resampling.LANCZOS) if aa != 1 else out


def paper(size):
    w, h = size
    bg = Image.new('RGB', (1, h))
    for i in range(h):
        v = i/h
        k = round(196 + 42*v - 10*max(0, 6*v-5))
        bg.putpixel((0, i), (k-4, k+1, k+2))
    return bg.resize(size)


def preview(args, studio):
    im = studio.render(args.tier, size=(860, 490) if args.part in ('hand', 'left_hand') else (660, 880),
                       yaw=args.yaw, pitch=args.pitch, core=args.core, pose=args.pose, part=args.part,
                       diagnostic=args.wearer)
    out = paper(im.size)
    out.paste(im, mask=im)
    out.save(args.out / 'quick.png')


CN = {'nano': '墨脉', 'quantum': '白弧', 'advanced': '日蚀'}
TITLE = '奇点迭代    /    ARMOUR'
INK = '#23343d'
MUTED = '#48616a'


def label(img, point, cn, en, size=24, anchor='lm', color=INK, bold=False):
    """Chinese on Windows, English fallback with no font files embedded."""
    face = 'msyhbd.ttc' if bold else 'msyh.ttc'
    try:
        font = ImageFont.truetype(face, size)
        value = cn
    except OSError:
        try:
            font = ImageFont.truetype('DejaVuSans.ttf', size)
        except OSError:
            font = ImageFont.load_default(size=size)
        value = en
    ImageDraw.Draw(img).text(point, value, font=font, fill=color, anchor=anchor)


def header(img, cn, en):
    w, _ = img.size
    factor = 4/3 if w == 3072 else 1
    margin, baseline = round(54*factor), round(94*factor)
    label(img, (margin, margin), TITLE, 'SINGULARITY ITERATION    /    ARMOUR', round(29*factor), bold=True)
    label(img, (w-margin, margin), cn, en, round(22*factor), 'rm', MUTED)
    ImageDraw.Draw(img).line((margin, baseline, w-margin, baseline), fill='#869ca1')


def shadow(dest, dx, dy, tier, yaw, pitch, span, origin, height):
    """Project the real quads onto the sole plane, blurring more distant casters more strongly."""
    from PIL import ImageChops
    m = view_matrix(yaw, pitch)
    scale = height/span
    world = np.concatenate([v[:, :3] for _, _, v in suit(tier, 'stand', None)])
    floor = float(world[:, 1].max())
    height_above = floor - world[:, 1]
    world[:, 1] = floor
    projected = ((world-origin) @ m.T)[:, :2]
    projected += height_above[:, None] * [0.36, -0.115]
    projected = projected * scale + [dx, dy]
    # The shadow mask extends into neighbouring cells on the shared stage.
    left, top = np.floor(projected.min(axis=0) - 5*scale).astype(int)
    right, bottom = np.ceil(projected.max(axis=0) + 5*scale).astype(int)
    polys = (projected - [left, top]).reshape(-1, 4, 2)
    mask = Image.new('L', (right-left, bottom-top))
    heights = height_above.reshape(-1, 4).min(axis=1)
    for lower, upper, softness, alpha in [(0, .35, .16, 120), (0, 2, .49, 76), (2, 9, .91, 45), (9, 45, 1.8, 41)]:
        layer = Image.new('L', mask.size)
        brush = ImageDraw.Draw(layer)
        for xy in polys[(heights >= lower) & (heights < upper)]:
            brush.polygon(xy.ravel().tolist(), fill=alpha)
        mask = ImageChops.screen(mask, layer.filter(ImageFilter.GaussianBlur(scale*softness)))
    dest.paste('#243e49', (left, top, right, bottom), mask)


def lineup(out, studio, rear):
    size = (3072, 1896)
    cell = (998, 1560)
    poster = paper(size)
    yaw, pitch, span, origin = (153 if rear else 27), 8, 41, (0, 7, 0)
    header(poster, ('背面' if rear else '正面') + '    /    实体模型离线预览    ·    无辉光',
           ('BACK' if rear else 'FRONT') + '    /    OFFLINE    ·    NO GLOW')
    for i, tier in enumerate(NAMES):
        x = size[0]//2 + (i-1)*cell[0]
        shadow(poster, x, 925, tier, yaw, pitch, span, origin, cell[1])
        model = studio.render(tier, cell, yaw, pitch, span=span, pose='stand', origin=origin)
        place(poster, model, (x, 925))
        label(poster, (x, 1737), CN[tier], NAMES[tier], 45, 'mm', bold=True)
        label(poster, (x, 1805), NAMES[tier], '', 29, 'mm', MUTED)
    poster.save(out / ('rear.png' if rear else 'front.png'))


def place(img, model, center):
    x, y = center
    img.paste(model, (x-model.width//2, y-model.height//2), model)


def plate(out, studio, tier):
    sheet = paper((2048, 1664))
    header(sheet, CN[tier] + '    /    八视图', NAMES[tier] + '    /    VIEWS')
    views = [('正面', 'FRONT', 0, 0), ('左侧', 'LEFT', 90, 0), ('背面', 'BACK', 180, 0),
             ('右侧', 'RIGHT', -90, 0), ('前斜视', 'FRONT 3/4', -35, 14),
             ('后斜视', 'REAR 3/4', -145, 14), ('俯视', 'ABOVE', 0, 73), ('仰视', 'BELOW', 0, -68)]
    for i, (cn, en, yaw, pitch) in enumerate(views):
        x, y = 256+(i%4)*512, 456+(i//4)*758
        im = studio.render(tier, (490, 672), yaw, pitch, span=41 if i < 6 else None, origin=(0, 7, 0) if i < 6 else None)
        place(sheet, im, (x, y))
        label(sheet, (x, y+355), cn, en, 23, 'mm')
    sheet.save(out / (tier + '.png'))


def details(out, studio, tier):
    sheet = paper((2560, 1966))
    header(sheet, CN[tier] + '    /    结构细节', NAMES[tier] + '    /    DETAILS')
    for i, (name, cn, yaw, pitch) in enumerate((
            ('head', '头盔', 28, 11), ('chest', '胸甲', -17, 5), ('back', '背部', 163, 11),
            ('arm', '右臂', -58, 9), ('boots', '战靴', 24, 16), ('hand', '第一人称右手局部', 0, 0))):
        x, y = 440+(i%3)*840, 550+(i//3)*892
        if name == 'hand':
            # Bottom-right crop of the 70-degree empty-hand perspective.
            im = studio.render(tier, (2520, 1418), part='hand', aa=1).crop((1656, 662, 2412, 1418))
        else:
            im = studio.render(tier, (756, 756), yaw, pitch, name)
        place(sheet, im, (x, y))
        label(sheet, (x, y+421), cn, name.upper(), 27, 'mm')
    sheet.save(out / (tier + '-details.png'))


def first_and_far(out, studio):
    first = paper((1860, 1280))
    header(first, '空手视角    /    70° 透视近似    ·    远景轮廓', 'EMPTY HAND    /    70° APPROXIMATION    ·    DISTANCE')
    for i, tier in enumerate(NAMES):
        x = 330 + 600*i
        label(first, (x, 170), CN[tier], NAMES[tier], 26, 'mm', bold=True)
        for k, hand in enumerate(('hand', 'left_hand')):
            card = paper((568, 320))
            arm = studio.render(tier, card.size, part=hand)
            card.paste(arm, mask=arm)
            place(first, card.convert('RGBA'), (x, 386+342*k))
        for j, yaw in enumerate((0, 25, 155, 180)):
            model = studio.render(tier, (122, 222), yaw, 6, span=41, origin=(0, 7, 0))
            place(first, model, (x-210+j*140, 1062))
            distant = studio.render(tier, (34, 62), yaw, 6, span=41, origin=(0, 7, 0))
            place(first, distant, (x-210+j*140, 1207))
    first.save(out / 'first-person.png')


def poses(out, studio):
    sheet = paper((2304, 1990))
    header(sheet, '动作定格    /    离线骨骼姿态', 'MOTION    /    OFFLINE RIG SNAPSHOTS')
    views = [('combat', '战斗', -34, 15), ('flight', '巡航', 56, 30),
             ('brake', '急刹', -55, 6), ('slam', '坠击', 55, -16), ('land', '着陆', -33, 5)]
    for i, (pose, cn, yaw, pitch) in enumerate(views):
        x = 288 + i*432
        label(sheet, (x, 155), cn, pose.upper(), 22, 'mm')
        for j, tier in enumerate(NAMES):
            im = studio.render(tier, (428, 572), yaw, pitch, pose=pose)
            place(sheet, im, (x, 470+j*588))
    sheet.save(out / 'poses.png')


def mixed(out, studio):
    sheet = paper((2304, 1990))
    header(sheet, '混穿与单件    /    从左至右按头、胸、腿、足分件', 'MIXED SETS   /   HEAD, CHEST, LEGS, BOOTS')
    sets = [
        (('quantum', 'nano', 'quantum', 'nano'), None, 26),
        (('nano', 'quantum', 'nano', 'quantum'), None, -28),
        (('nano', 'advanced', 'advanced', 'nano'), 'propulsion', 156),
        (('advanced', 'advanced', 'nano', 'advanced'), 'gravity', -156),
    ]
    for i, (outfit, core, yaw) in enumerate(sets):
        x = 300 + i*568
        model = studio.render(outfit[1], (540, 722), yaw, 11, pose='stand', outfit=outfit, core=core,
                              span=41, origin=(0, 7, 0))
        place(sheet, model, (x, 500))
        label(sheet, (x, 881), '  /  '.join(CN[k] for k in outfit), '  /  '.join(k[:3].upper() for k in outfit), 22)
        for j, tier in enumerate(('nano', 'quantum')):
            part = list(SLOTS.values())[i]
            y = 1148+j*534
            # No icon spacing here. Keep centres and poses exactly as worn.
            slot = studio.render(tier, (514, 424), 22, 11, part)
            place(sheet, slot, (x, y))
            caption = CN[tier] + '    /    ' + ('头盔', '胸甲', '护腿', '战靴')[i]
            label(sheet, (x, y+243), caption, NAMES[tier] + '    /    ' + part.upper(), 22)
    sheet.save(out / 'mixed.png')


def core_lineup(out, studio):
    sheet = paper((2560, 1792))
    header(sheet, '核心与整装轮廓    /    同比例后视', 'FRAME COMPARISON   /   REAR   /   SAME SCALE')
    for i, (tier, key, cn) in enumerate((
            ('quantum', None, '标准装配'), ('quantum', 'solar', '太阳能阵列 Ⅲ'),
            ('advanced', 'propulsion', '高级推进核心'), ('advanced', 'gravity', '引力壁垒核心'))):
        x = 350 + 620*i
        model = studio.render(tier, (608, 960), 163, 11, pose='stand', core=key, origin=(0, 7, 0), span=41)
        place(sheet, model, (x, 591))
        label(sheet, (x, 1080), CN[tier] + '    /    ' + cn, NAMES[tier] + '    /    ' + (key or 'BASE').upper(),
              24, bold=True)
        if i < 2:
            close = studio.render(tier, (588, 542), 158, 35, 'head', core=key, span=17.6, origin=(0, -5, 0))
        else:
            close = studio.render(tier, (588, 542), -164, -8, 'back', core=key, span=17.7, origin=(0, 5.7, 5))
        place(sheet, close, (x, 1435))
    sheet.save(out / 'core-lineup.png')


def accessories(out, studio):
    sheet = paper((2048, 1490))
    header(sheet, '核心    /    安装状态', 'FRAME CORES    /    FIT')
    for i, (key, cn, part, yaw, pitch) in enumerate((
            ('solar', '太阳能阵列 Ⅲ', 'head', -136, 47), ('propulsion', '高级推进', 'back', 152, 13),
            ('gravity', '引力壁垒', 'back', 152, 13))):
        x = 352+672*i
        label(sheet, (x, 150), cn, key.upper(), 24, 'mm', bold=True)
        for j, core in enumerate((None, key)):
            tier = 'advanced' if core in ('propulsion', 'gravity') else 'quantum'
            im = studio.render(tier, (616, 578), yaw, pitch, part=part, core=core,
                               span=18 if part == 'head' else 20, origin=(0, -5, 0) if part == 'head' else None)
            place(sheet, im, (x, 470+j*640))
            label(sheet, (x, 790+j*640), '装配后' if j else '装配前', 'FITTED' if j else 'BARE', 21, 'mm', MUTED)
    sheet.save(out / 'cores.png')

    solar = paper((2048, 1560))
    header(solar, '太阳能阵列    /    纳米铰链与量子阵列', 'SOLAR    /    NANO HINGES AND QUANTUM ARRAYS')
    for j, tier in enumerate(('nano', 'nano', 'quantum')):
        for i, key in enumerate(('solar1', 'solar2', 'solar') if j == 2 else
                                (None, 'solar1_closed', 'solar1') if j == 0 else (None, 'solar2_closed', 'solar2')):
            x, y = 352+672*i, 338+474*j
            im = studio.render(tier, (644, 410), -149 if j == 2 else 27, 39 if j == 2 else 30, 'head', core=key, span=18.5, origin=(0, -6, 0))
            place(solar, im, (x, y))
            desc = ('基础', '收拢', '展开')[i] if j < 2 else '阵列 ' + str(i+1)
            caption = (CN[tier] + '    /    阵列 ' + str(j+1) + '    /    ' + desc) if j < 2 else CN[tier] + '    /    ' + desc
            label(solar, (x, y+213), caption, NAMES[tier] + '    /    ' + (key or 'BARE').upper(), 21, 'mm')
    solar.save(out / 'solar.png')

    units = paper((2048, 1730))
    header(units, '装甲模块    /    甲面替换与组合', 'NANO MODULES   /   QUANTUM UNITS')
    for i, tier in enumerate(('nano', 'quantum')):
        for j, (yaw, core, cn) in enumerate(((-24, None, '正面'), (-24, 'units', '正面装配'),
                                             (156, None, '背面'), (156, 'units', '背面装配'))):
            x, y = 256+512*j, 466+797*i
            im = studio.render(tier, (504, 698), yaw, 10, core=core, span=41, origin=(0, 7, 0))
            place(units, im, (x, y))
            label(units, (x, y+361), CN[tier] + '    /    ' + cn,
                  NAMES[tier] + ('    /    FITTED' if core else '    /    BARE'), 22, 'mm')
    units.save(out / 'modules.png')


def turntable(out, studio):
    """Small offscreen animation. Each frame is rasterised from the vertex data, not a warped image."""
    frames = []
    cell = (340, 504)
    background = paper((1056, 584))
    for i, tier in enumerate(NAMES):
        x = 528+(i-1)*344
        label(background, (x, 548), CN[tier] + '    /    ' + NAMES[tier], NAMES[tier], 17, 'mm', bold=True)
    for yaw in range(0, 360, 10):
        frame = background.copy()
        for i, tier in enumerate(NAMES):
            im = studio.render(tier, cell, yaw, 8, pose='stand', origin=(0, 7, 0), span=41)
            place(frame, im, (528+(i-1)*344, 265))
        frames.append(frame)
    frames[0].save(out / 'turntable.webp', save_all=True, append_images=frames[1:], quality=91, method=3,
                   duration=110, loop=0)


def deployment(out, studio):
    """Isolate the deployed hardware in torso space. Linear keys and entry blend follow FlightVisual."""
    frames, holds = [], []
    for clip, steps in [('boost', 10), ('retract', 12)]:
        for step in range(steps+1):
            frame = paper((1280, 652))
            for i, (tier, yaw, core) in enumerate((('quantum', 106, None), ('advanced', 152, 'propulsion'))):
                x = 320+i*640
                model = studio.render(tier, (620, 568), yaw, -8, 'back', core=core, span=21,
                                      origin=(0, 4.8, 4.2), motion=(clip, step*.05))
                place(frame, model, (x, 300))
                label(frame, (x, 610), ('白弧    /    标准背架', '日蚀    /    高级推进核心')[i],
                      ('QUANTUM    /    BASE', 'ADVANCED    /    PROPULSION')[i], 21, 'mm', bold=True)
            frames.append(frame)
            holds.append(500 if step == steps else 50)
    frames[0].save(out / 'deployment.webp', save_all=True, append_images=frames[1:], quality=91, method=3,
                   duration=holds, loop=0)


def fit(out, studio):
    """Diagnostic only. Outer includes a worst-case fully opaque hat, sleeves, coat and trousers."""
    for tier in NAMES:
        sheet = paper((2850, 1970))
        header(sheet, CN[tier] + '    /    皮肤包络检查    ·    品红为可见的代理人体',
               NAMES[tier] + '    /    EXPOSED TEST VOLUME IN MAGENTA')
        for k, dims in enumerate(('steve', 'alex', 'steve_outer', 'alex_outer')):
            y = 378+k*447
            label(sheet, (39, y), dims.split('_')[0].upper(), dims.upper(), 21, 'lm', bold=True)
            label(sheet, (39, y+35), '含外层' if k > 1 else '基础层', '', 19, 'lm', MUTED)
            for i, (pose, yaw, pitch) in enumerate((('idle', 34, 9), ('idle', 146, 8), ('idle', -25, -31),
                                                   ('combat', -42, 18), ('brake', 46, 27), ('land', -121, 17),
                                                   ('flight', 67, 28), ('slam', -57, -25))):
                x = 306+i*334
                if k == 0:
                    label(sheet, (x, 143), pose.upper() + '    /    ' + str(yaw) + '°', pose.upper(), 20, 'mm')
                im = studio.render(tier, (320, 424), yaw, pitch, pose=pose, diagnostic=dims)
                place(sheet, im, (x, y))
        sheet.save(out / ('fit-' + tier + '.png'))


def catalogue(args, studio):
    out = args.out
    if args.mode == 'turntable':
        turntable(out, studio)
    if args.mode == 'deployment':
        deployment(out, studio)
    if args.mode == 'fit':
        fit(out, studio)
    if args.mode in ('all', 'lineup'):
        lineup(out, studio, False)
        lineup(out, studio, True)
    for tier in NAMES if args.mode == 'all' else [args.tier]:
        if args.mode in ('all', 'plate'):
            plate(out, studio, tier)
            details(out, studio, tier)
    if args.mode in ('all', 'poses'):
        poses(out, studio)
        first_and_far(out, studio)
    if args.mode in ('all', 'cores'):
        accessories(out, studio)
        core_lineup(out, studio)
    if args.mode in ('all', 'mixed'):
        mixed(out, studio)


def icons(args, studio):
    """Small inv. sprites from actual slot geometry, with a binary cutout and one-pixel keyline."""
    dest = args.out / 'icons'
    dest.mkdir(exist_ok=True)
    comparison = Image.new('RGB', (4*36, 4*36), '#c6c6c6')
    pen = ImageDraw.Draw(comparison)
    for row, tier in enumerate(('nano', 'quantum')):
        for col, part in enumerate(SLOTS.values()):
            im = studio.render(tier, (32, 32), (19, 0, 0, 8)[col], (10, 8, 5, 11)[col], part, aa=10, icon=True)
            alpha = im.getchannel('A').point(lambda x: 255 if x >= 112 else 0)
            rgb = ImageEnhance.Color(im.convert('RGB')).enhance(1.08 if tier == 'nano' else 1.21)
            if tier == 'nano':
                rgb = rgb.point(lambda x: int(255*(x/255)**.88))
            rgb = rgb.filter(ImageFilter.UnsharpMask(radius=1.35, percent=88, threshold=4))
            sprite = Image.new('RGBA', im.size, (0, 0, 0, 0))
            sprite.paste('#141c25', (0, 0, 32, 32), alpha.filter(ImageFilter.MaxFilter(3)))
            sprite.paste(rgb, (0, 0), alpha)
            path = piece(tier, list(SLOTS)[col]) + '.png'
            sprite.save(dest / path)
            with Image.open(ASSETS / 'textures/item' / path) as item:
                old = item.convert('RGBA').resize((32, 32), Image.Resampling.NEAREST)
            for i, img in enumerate((old, sprite)):
                x, y = col*36, (row*2+i)*36
                pen.rectangle((x, y, x+35, y+35), fill='#8b8b8b')
                pen.line((x, y+35, x, y, x+34, y), fill='#373737', width=2)
                pen.line((x, y+35, x+35, y+35, x+35, y+1), fill='#ffffff', width=2)
                comparison.paste(img, (x+2, y+2), img)
    comparison.resize((864, 864), Image.Resampling.NEAREST).save(args.out / 'inventory.png')


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('mode', nargs='?', default='quick', choices=['quick', 'all', 'icons', 'turntable', 'deployment', 'fit', 'mixed', 'lineup', 'plate', 'cores', 'poses'])
    cli.add_argument('tier', nargs='?', default='nano', choices=NAMES)
    cli.add_argument('--pose', default='idle', choices=POSES)
    cli.add_argument('--core', choices=[*CORES, 'solar1_closed', 'solar2_closed', 'units'])
    cli.add_argument('--part', default='full', choices=['full', 'head', 'chest', 'back', 'arm', 'hand', 'left_hand'])
    cli.add_argument('--wearer', choices=['steve', 'alex', 'steve_outer', 'alex_outer'],
                     help='quick only: overlay skin envelopes in magenta')
    cli.add_argument('--basic', action='store_true', help='Diffuse light only, no ambient occlusion')
    cli.add_argument('--out', type=Path, default=ROOT.parent / 'proof')
    cli.add_argument('--yaw', type=float)
    cli.add_argument('--pitch', type=float, default=8)
    args = cli.parse_args()
    if args.mode == 'quick' and args.core:
        if args.tier == 'quantum' and args.core in ('propulsion', 'gravity'):
            args.tier = 'advanced'
        if args.tier == 'nano' and args.core in ('gravity', 'propulsion'):
            cli.error('Only a quantum chestplate supports this core')
        if args.tier != 'nano' and args.core.endswith('_closed'):
            cli.error('Folding solar panels require a nano helmet')
    if args.yaw is None:
        args.yaw = {'back': 156, 'arm': -60}.get(args.part, 27)
    args.out.mkdir(exist_ok=True, parents=True)
    studio = Studio(args.basic or args.mode == 'turntable')
    if args.mode == 'icons':
        icons(args, studio)
    elif args.mode == 'quick':
        preview(args, studio)
    else:
        catalogue(args, studio)


if __name__ == '__main__':
    main()
