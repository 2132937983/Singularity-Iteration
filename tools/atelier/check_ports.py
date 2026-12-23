# SPDX-License-Identifier: Apache-2.0
"""Check the shipped rig, not the builder's in-memory mesh. Run after bake.py.

The two quantum shells share the articulated hardware. Verify face ownership, the
ten RCS marks, the two heel ports, the graviton emitter and both accelerating pods.
Rays start at the actual outlet and point away from the posed surface. Also
exercise the bearings, core clearances and collectors of the editable Cubes
in model pixels, with positive separation and negative seating depth.
"""
from collections import Counter
from dataclasses import dataclass
from pathlib import Path
import json
import math
import re
import struct

import numpy as np
from PIL import Image
from reader import rot_matrix


ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'src/main/resources/assets/mio_icif'
MODELS = ASSETS / 'armor_models'
TABLE = ROOT / 'src/main/java/com/miophas/singularity_iteration/common/suit/QuantumNozzles.java'
ORIGIN = {'body': (0, 0, 0), 'head': (0, 0, 0), 'left_arm': (5, 2, 0), 'right_arm': (-5, 2, 0),
          'left_leg': (1.9, 12, 0), 'right_leg': (-1.9, 12, 0)}
SLOTS = {'head': 'helmet', 'chest': 'chestplate', 'legs': 'leggings', 'feet': 'boots'}


def load(file):
    return json.loads(file.read_text(encoding='utf8'))


def row(q):
    # Same 23 floats and signed zeros as QuantumRig.Face. The armory tag is separate.
    return struct.pack('<23f', *q['v'], *q['n'])


def check_close(a, b, label):
    np.testing.assert_allclose(a, b, atol=.0001, rtol=0, err_msg=label)


def centre_face(mounts, name, point, axis):
    for quad in mounts[name]:
        vertices = np.reshape(quad['v'], (4, 5))
        if np.linalg.norm(np.subtract(quad['n'], axis)) < .0001 and np.linalg.norm(vertices[:, :3].mean(0) - point) < .001:
            return vertices
    raise AssertionError(f'{name}: missing outlet at {point}, normal {axis}')


def clear(triangles, origin, axis, label):
    # Double-sided Möller–Trumbore intersection, on Minecraft's 0–2 diagonal.
    edge1, edge2 = triangles[:, 1] - triangles[:, 0], triangles[:, 2] - triangles[:, 0]
    h = np.cross(axis, edge2)
    det = (edge1 * h).sum(1)
    valid = np.abs(det) > 1e-8
    inv = 1 / np.where(valid, det, 1)
    rel = origin - triangles[:, 0]
    u = inv * (rel * h).sum(1)
    q = np.cross(rel, edge1)
    v = inv * (axis * q).sum(1)
    d = inv * (edge2 * q).sum(1)
    hits = d[valid & (u >= 0) & (v >= 0) & (u + v <= 1) & (d > .001)]
    if len(hits):
        raise AssertionError(f'{label}: obstruction at {min(hits):.4f} px')


def mesh(quads, part):
    xyz = np.array([q['v'] for q in quads]).reshape(-1, 4, 5)[:, :, :3] + ORIGIN[part.replace('_hand', '_arm')]
    return np.vstack((xyz[:, (0, 1, 2)], xyz[:, (0, 2, 3)]))


@dataclass
class Box:
    name: str
    center: np.ndarray
    rotation: np.ndarray
    half: np.ndarray
    bone: str = ""

    def pose(self, pivot, degrees, translation):
        turn = np.asarray(rot_matrix(degrees, 0, 0))
        center = turn @ (self.center - pivot) + pivot + translation
        return Box(self.name, center, turn @ self.rotation, self.half, self.bone)


def boxes(name):
    """Compose Blockbench group transforms before testing the carrier in MC space."""
    model = load(Path(__file__).parent / 'sources' / (name + '.bbmodel'))
    groups = {g['uuid']: g for g in model.get('groups', [])}
    cubes = {e['uuid']: e for e in model['elements']}
    result = {}

    def visit(nodes, section, parent, shift, bone=""):
        for node in nodes:
            group = isinstance(node, dict)
            obj = groups.get(node['uuid'], node) if group else cubes[node]
            if obj.get('export') is False:
                continue
            pivot = np.array(obj.get('origin', (0, 0, 0)))
            rotation = parent @ rot_matrix(*obj.get('rotation', (0, 0, 0)))
            offset = shift + (parent - rotation) @ pivot
            if group:
                label = obj['name'].split('__')
                visit(node['children'], label[0] if len(label) == 3 else section, rotation, offset,
                      label[1] if len(label) == 3 else bone)
            else:
                low, high = np.asarray(obj['from']), np.asarray(obj['to'])
                center = rotation @ ((low + high)/2) + offset
                half = (high - low)/2 + obj.get('inflate', 0)
                result.setdefault(section, []).append(Box(obj['name'], center, rotation, half, bone))
    visit(model['outliner'], None, np.diag([-1., -1., 1.]), np.array([0., 24., 0.]))
    return result


def gap(a, b):
    # Separating axes of two oriented boxes: six face normals and nine edge pairs.
    ra, rb = a.rotation, b.rotation
    axes = np.vstack((ra.T, rb.T, np.cross(ra.T[:, None], rb.T).reshape(-1, 3)))
    length = np.linalg.norm(axes, axis=1)
    keep = length > 1e-7
    axes = axes[keep] / length[keep, None]
    return (abs(axes @ (a.center - b.center)) - abs(axes @ ra) @ a.half - abs(axes @ rb) @ b.half).max()


def separation(first, second):
    return min(gap(a, b) for a in first for b in second)


def check_collectors(frame, nano=False):
    margins = []
    for level in range(1, 3 if nano else 4):
        group = ('solar_array_' if nano else 'module_solar_array_') + str(level)
        panel = frame[group]
        if separation([panel[0]], frame['helmet']) >= 0:
            raise AssertionError(f'{group}: detached collector base')
        leaves = panel[3:]  # three fixed Cubes, as in the attachment animation
        if sum(c.name == 'photovoltaic tile' for c in leaves) != 2*level:
            raise AssertionError(f'{group}: expected {2*level} tiles')
        if nano:
            source = MODELS / 'attachments' / f'solar_array_{level}_nano_helmet.json'
            anim = load(source)['segments'][1]['anim']
            for angle in np.linspace(anim['closed'], anim['open'], 21):
                posed = [b.pose(anim['pivot'], angle, 0) for b in leaves]
                margins.append(separation(posed, frame['helmet']))
        else:
            margins.append(separation(leaves, frame['helmet']))
            for y in (-.1, .1):
                halo = [b.pose(0, 0, (0, y, 0)) for b in frame['halo']]
                margins.append(separation(panel, halo))
        if min(margins) <= 0:
            raise AssertionError(f'{group}: collector hit crown or halo')
    return min(margins)


def check_support(frame, pivots, boost):
    seat, clearance = [], []
    root = pivots['armorBody_float'] * (1,-1,1) + (0,24,0)
    wing = boost['armorBody_float']
    for side, sign in (('left', 1), ('right', -1)):
        bone = 'module_mach_pod_' + side
        hinge = pivots[bone] * (1,-1,1) + (0,24,0)
        bearing, = [b for b in frame['wing'] if b.name == 'shoulder bearing' and sign*b.center[0] > 0]
        pod = frame['mach_pod_' + side] + frame['mach_rail_' + side]
        trunnion, = [b for b in pod if b.name == 'trunnion']
        for y in (-.12, .12):
            seat.append(-gap(bearing.pose(0, 0, (0, y, 0)), trunnion))
        for t in np.linspace(0, 1, 21):
            base = bearing.pose(root, wing['rotation'][0]*t, wing['position'] * np.array([t,-t,t]))
            posed = [b.pose(hinge, boost[bone]['rotation'][0]*t, boost[bone]['position'] * np.array([t,-t,t])) for b in pod]
            axle, = [b for b in posed if b.name == 'trunnion']
            seat.append(-gap(base, axle))
            clearance.append(separation(posed, frame['module_propulsion']))
        clearance.append(separation(pod, frame['module_graviton']))
        if min(seat) <= 0 or min(clearance) <= 0:
            raise AssertionError(f'{bone}: lost bearing contact or intersected core')
    return min(seat), min(clearance)


def java_ports():
    ports = {}
    for name, part, fields in re.findall(r'Nozzle\.of\("(\w+)",\s*Part\.(\w+),([^)]*?),\s*Kind\.', TABLE.read_text()):
        numbers = np.array([float(v.strip().rstrip('F')) for v in fields.split(',')])
        ports[name] = part.lower(), numbers[:3], numbers[3:]
    if len(ports) != 15:
        raise AssertionError('Cannot read QuantumNozzles table')
    return ports


def check():
    rig = load(MODELS / 'quantum_mounts.json')
    mounts = rig['parts']
    segments = {s['name']: s for s in rig['segments']}
    bindings = load(MODELS / 'quantum_bindings.json')['flight']['sockets']
    geo = load(ASSETS / 'geo/quantum_armor.geo.json')['minecraft:geometry'][0]
    pivots = {b['name']: np.array(b['pivot']) for b in geo['bones'] if 'pivot' in b}
    ports = java_ports()
    if len(bindings) != 10 or {s['bone'] for s in bindings} != {n for n in ports if n.startswith('rcs_')}:
        raise AssertionError('RCS names and count must agree across Java and the flight bindings')
    with Image.open(ASSETS / 'textures/models/armor/quantum_mounts_glow.png') as image:
        for binding in bindings:
            name = binding['bone']
            part, pos, axis = ports[name]
            if part != segments[name]['part'] or segments[name]['slot'] != binding['equipment_slot']:
                raise AssertionError(f'{name}: wrong limb or slot')
            bedrock = (pos + ORIGIN[part]) * (1, -1, 1) + (0, 24, 0)
            check_close(pivots[name], bedrock, name)
            check_close(binding['pivot'], bedrock, name)
            check_close(binding['outward'], axis * (1, -1, 1), name)
            uv = centre_face(mounts, name, pos - .03 * axis, axis)[:, 3:].mean(0)
            x, y, w, h = binding['atlas_rect']
            check_close(uv, [(x+w/2)/image.width, (y+h/2)/image.height], name)
            if max(image.getpixel((int(x+w/2), int(y+h/2)))[:3]) == 0:
                raise AssertionError(f'{name}: emissive tile is black')
    _, gyro, axis = ports['gyro']
    centre_face(mounts, 'module_graviton', gyro - .03 * axis, axis)
    for side in ('left', 'right'):
        _, pos, axis = ports['sole_' + side]
        centre_face(mounts, 'hover_strip_' + side, pos, axis)
        _, pad, _ = ports['pad_' + side]
        check_close(pad, ports['rcs_locator_shoulder_' + side + '_up'][1], side)

    boost = load(ASSETS / 'animations/quantum_armor.animation.json')['animations']['animation.quantum.mach4_sustain']['bones']
    print(f"nano  2 collectors, minimum clearance {check_collectors(boxes('nano'), True):.4f} px")
    for prefix in ('quantum_', 'quantum_apex_'):
        shell = {k: load(MODELS / (prefix + piece + '.json'))['parts'] for k, piece in SLOTS.items()}
        rows = {(slot, part): Counter(map(row, faces)) for slot, pieces in shell.items() for part, faces in pieces.items()}
        deployed = set()
        for name, s in segments.items():
            expected = s['kind'] in ('halo', 'wing', 'mach_pod', 'mach_rail')
            if expected != s['moving']:
                raise AssertionError(f'{name}: incorrect deployment flag')
            if not expected and s['kind'] not in ('hover_strip', 'rcs'):
                continue
            for face in mounts[name]:
                key = row(face)
                if rows[s['slot'], s['part']][key] != 1:
                    raise AssertionError(f'{prefix}{name}: physical face absent or repeated')
                if expected:
                    deployed.add((s['slot'], s['part'], key))
        standing = np.vstack([mesh(faces, part) for pieces in shell.values() for part, faces in pieces.items()])
        import panel_state
        optional = np.vstack([mesh(panel_state.pose(g, t), panel['part'])
                              for piece in SLOTS.values()
                              for panel in load(MODELS / (prefix + piece + '.json'))['panels']
                              for g in panel['groups'] for t in ((0,.5,1) if 'turn' in g or 'move' in g else (0,))])
        gravity = np.vstack((standing, optional, mesh(mounts['module_graviton'], 'body')))
        either = np.vstack((gravity, mesh(mounts['module_propulsion'], 'body')))
        for name, (part, pos, axis) in ports.items():
            if name.startswith('pad_'):
                continue
            body = gravity if name == 'gyro' else either
            # Include the first and last rows of the aperture, where an overhanging shoulder rail can block it.
            fixture = 'module_graviton' if name == 'gyro' else name.replace('sole_', 'hover_strip_')
            point = pos if name.startswith('sole_') else pos - .03 * axis
            a, b, _, d = centre_face(mounts, fixture, point, axis)[:, :3]
            for u in np.linspace(.05, .95, 5):
                for v in np.linspace(.05, .95, 5):
                    clear(body, ORIGIN[part] + a + u*(b-a) + v*(d-a), axis, prefix + name)
        for side, sign in (('left', 1), ('right', -1)):
            pod, rail = 'mach_pod_' + side, 'mach_rail_' + side
            hinge = np.array([sign * 2.83, 5.35, 7.29])
            bone = 'module_' + pod
            check_close(pivots[bone], hinge * (1,-1,1) + (0,24,0), bone)
            check_close(boost[bone]['rotation'], [38, 0, 0], bone)
            check_close(boost[bone]['position'], [0, -.55, .42], bone)
            centre_face(mounts, pod, hinge, [0, -1, 0])
            centre_face(mounts, rail, hinge + (0, 6.08, 0), [0, 1, 0])
            moving = mesh(mounts[pod] + mounts[rail], 'body')
            removed = {row(q) for q in mounts[pod] + mounts[rail]}
            fixed = mesh([q for q in shell['chest']['body'] if row(q) not in removed], 'body')
            if prefix == 'quantum_apex_':
                fixed = np.vstack((fixed, mesh(mounts['module_propulsion'], 'body')))
            fixed = np.vstack((fixed, optional))
            for step in np.linspace(0, 1, 21):
                angle = math.radians(38 * step)
                c, s = math.cos(angle), math.sin(angle)
                axis = np.array([0, c, s])
                pivot = hinge + step * np.array([0, .55, .42])
                posed = (moving - hinge) @ np.array([[1,0,0], [0,c,s], [0,-s,c]]) + pivot
                clear(np.vstack((fixed, posed)), pivot + 6.08 * axis, axis, f'{prefix}{pod} {step:.2f}')
        frame = boxes(prefix.rstrip('_'))
        seat, margin = check_support(frame, pivots, boost)
        print(f'{prefix}  {len(deployed)} moving quads, 10 RCS + 2 heel ports + gyro (5x5), 42 pod rays clear; '
              f'bearing seat {seat:.4f}, core clearance {margin:.4f}, 3 collectors {check_collectors(frame):.4f} px')


if __name__ == '__main__':
    check()
