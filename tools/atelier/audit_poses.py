# SPDX-License-Identifier: Apache-2.0
"""Offline panel pressure test. Report the deepest contact for each cross-bone pair.

The shell is a collider, never a test subject. Evaluate all grades and alternative
panel details against it, including partial travel. This is a conservative sweep
of possible contacts rather than a single playable loadout.
"""
import argparse
import json
from pathlib import Path

import numpy as np

import check_ports as cp
from audit_units import pairs
from bake import load, MODELS, NAMES
from mesh import PIVOT, SLOTS
from panel_state import matrix
import preview as p


def parts(name):
    boxes = cp.boxes(name)
    found = set()
    # Use the original opaque carrier to distinguish a new contact from one in an
    # existing joint. A replacement face is never included in either collision list.
    hosts = {(slot, b.bone, tuple(b.center.round(6)), tuple(b.half.round(6))): b for slot in SLOTS for b in boxes[slot]}
    for slot in SLOTS:
        piece = load(MODELS / f'{name}_{slot}.json')
        for panel in piece['panels']:
            for index, group in enumerate(panel['groups']):
                key = group['name']
                assert key not in found, key
                found.add(key)
                blocks = boxes[key]
                # The first Cube has the full host's dimensions but only ONE painted
                # face. Other cubes may share its group, so omit just this element.
                if index == 0:
                    assert blocks[0].name.endswith(' / skin'), (name, key)
                    skin = blocks[0]
                    on_shell=skin.center+np.asarray(panel['normal'])*panel.get('inset',0)
                    carrier = hosts[slot, skin.bone, tuple(on_shell.round(6)), tuple(skin.half.round(6))]
                    assert np.allclose(carrier.rotation, skin.rotation)
                    panel = dict(panel, carrier=carrier)
                    blocks = blocks[1:]
                for box in blocks:
                    assert box.bone == panel['part'], (name, key, box.bone)
                    yield key, panel, group, box
    assert found and found == {k for k in boxes if k.startswith('panel_')}, name
    for role, blocks in boxes.items():
        if role in found or (name == 'quantum' and role in ('module_graviton', 'module_propulsion')):
            continue
        for box in blocks:
            yield role, None, None, box


def pose_boxes(data, pose, travel, moving):
    points = p.rig(pose)
    panels, frame = [], []
    for role, panel, group, box in data:
        bone = box.bone.replace('_hand', '_arm')
        r, t = points[bone]
        pos, rot = box.center - PIVOT[bone], box.rotation
        if group is not None:
            # The JSON hinge and slide axes are already in local limb space.
            m, shift = matrix(group, travel)
            pos, rot = m @ pos + shift, m @ rot
        elif pose == 'flight' and role in moving:
            axes = np.zeros((3, 8), dtype=float)
            axes[:, :3], axes[:, 5:] = pos, rot.T
            p.hinges(axes, moving[role], None)
            pos, rot = axes[0, :3], axes[:, 5:].T
        world = cp.Box(box.name, r @ pos + t, r @ rot, box.half, bone)
        (panels if panel else frame).append((world, role, panel, group))
    return panels, frame


def exclusive(a, b):
    _, _, first, ga = a
    _, _, second, gb = b
    if ga.get('pair') == '!' + second['id'] or gb.get('pair') == '!' + first['id']:
        return True
    same = (first['slot'], first['id']) == (second['slot'], second['id'])
    return same and ga.get('mk') and gb.get('mk') and ga['mk'] != gb['mk']


def diagnose(name):
    data = list(parts(name))
    moving = {s['name']: s for s in load(MODELS/'quantum_mounts.json')['segments'] if s['moving']}
    report = {}
    for pose in ('idle', 'stand', 'flight', 'combat', 'brake', 'slam', 'land'):
        hits = {}
        points = p.rig(pose)
        for travel in (0., .5, 1.):
            units, shell = pose_boxes(data, pose, travel, moving)
            targets = units + shell
            for i, j, depth, _ in pairs([u[0] for u in units], [v[0] for v in targets]):
                a, section, panel, _ = units[i]
                b, role, other, _ = targets[j]
                if a.bone == b.bone or depth <= .01:
                    continue
                if other and (i >= j or exclusive(units[i], targets[j])):
                    continue
                label = f"{panel['id']}@{a.bone} / {other['id'] if other else role}@{b.bone}"
                if label not in hits or hits[label]['overlap'] < depth:
                    # SAT penetration measures the minimum separation distance, not foil thickness.
                    source = panel['carrier']
                    r, t = points[a.bone]
                    host = cp.Box(source.name, r @ (source.center-PIVOT[a.bone])+t,
                                  r @ source.rotation, source.half, a.bone)
                    baseline = max(0., float(-cp.gap(host, b)))
                    hits[label] = dict(overlap=depth, travel=travel, detail=a.name, contact=b.name,
                                       group=section, target=role, host=source.name,
                                       host_overlap=round(baseline, 5))
        for record in hits.values():
            record['overlap'] = round(record['overlap'], 5)
        report[pose] = hits
    return report


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--out', type=Path)
    args = parser.parse_args()
    result = {name: diagnose(name) for name in NAMES}
    encoded = json.dumps(result, indent=2)
    if args.out:
        args.out.parent.mkdir(parents=True, exist_ok=True)
        args.out.write_text(encoded+'\n', encoding='utf8')
    else:
        print(encoded)
