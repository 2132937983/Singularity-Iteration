# SPDX-License-Identifier: Apache-2.0
"""Flight surfaces and the five frame cores. Both quantum suits share mounting lands."""
from mesh import SIDES

def flight(m):
    'Shared rack. The acceleration cassette turns with its rail as one rigid assembly.'
    c = m.cube
    for s, side in SIDES:
        # A split square sight reference behind the occiput. Leave the central
        # keyway and the front of the crown clear for all three collector sizes.
        m.use('halo', s, 2)
        c('datum arch', 2.47, -10.91, 5.97, 3.24, .53, .59, 'ash',
          skin={'north': 'ice', 'south': 'ice', 'up': 'ivory'})
        c('datum upright', 3.82, -9.52, 5.97, .54, 2.25, .59, 'ivory',
          skin={'south': 'deep', 'west': 'ice', 'up': None})
        c('index shoe', 3.64, -8.13, 5.73, .94, .72, 1.02, 'deep',
          skin={'south': 'sky', 'down': 'alloy'})

        # The spar slides behind the shoulder blades. Its two outer folded
        # surfaces lean inward towards the waist, clear of the moving nozzles.
        m.use('wing', s, 2)
        c('spar root', 2.86, 3.28, 4.82, 2.03, 4.16, 1.94, 'deep',
          skin={'up': 'ash', 'east': 'rib'})
        c('suspension bar', 3.54, 3.15, 5.88, 3.03, 1.74, 1.69, 'alloy')
        c('shoulder bearing', 2.83, 4.49, 6.89, 1.93, 2.75, 1.94, 'deep',
          skin={'up': 'white', 'south': 'rib'})
        c('locking cap', 2.83, 2.54, 6.38, 1.62, 1.31, 1.95, 'ivory',
          skin={'south': 'ash', 'down': 'ink'})
        c('folded foil', 5.05, 4.81, 5.61, 1.18, 7.4, 1.28, 'deep', (0, 0, 8),
          skin={'up': 'white', 'east': 'ash'})
        c('foil vane', 5.10, 4.44, 6.36, .78, 5.92, .47, 'ivory', (0, 0, 8),
          skin={'east': 'sky', 'down': 'ash'})
        c('foil foot', 4.58, 8.11, 5.84, .69, 1.72, .99, 'ash', (0, 0, 8),
          skin={'down': 'sky'})

        x = 2.83
        m.use('mach_pod_' + side, s, 2)
        c('trunnion', x, 5.85, 7.29, 1.46, 1.00, 1.36, 'alloy', skin={'south': 'rib'})
        c('drive cassette', x, 7.61, 7.29, 2.08, 3.15, 2.14, 'deep',
          skin={'east': 'ash', 'up': 'alloy', 'down': 'rib'})
        c('thrust saddle', x, 7.22, 8.40, 1.68, 2.21, .48, 'ivory:register',
          skin={'up': 'white', 'down': 'alloy'})
        c('pilot slit', x, 7.64, 8.66, .51, 1.93, .24, 'ink', skin={'south': 'port'})
        m.use('mach_rail_' + side, s, 2)
        throat = c('throat', x, 9.535, 7.29, 1.52, .91, 1.60, 'rib', skin={'south': 'alloy', 'down': None})
        collar = c('locking collar', x, 10.265, 7.29, 1.52, .55, 1.60, 'deep',
                   skin={'south': 'dark', 'up': None})
        m.seam(throat, collar)
        c('bell', x, 10.84, 7.29, 1.96, .84, 2.00, 'deep', skin={'down': 'alloy'})
        c('exit', x, 11.28, 7.29, 1.19, .30, 1.21, 'ink', skin={'down': 'port'})
        for dx in (-.69, .69):
            c('brake rail', x+dx, 9.97, 8.20, .31, 2.19, .51, 'alloy', skin={'down': 'ice'})

        m.use('hover_strip_' + side, s)
        c('heel bearing', .19, 8.77, 3.40, 1.44, 3.01, 1.19, 'deep', skin={'south': 'ash'})
        c('lift shoe', .19, 10.13, 3.71, 1.35, .69, 1.43, 'alloy', skin={'south': 'rib'})
        c('lift port', .19, 10.46, 3.71, .87, .28, .91, 'ink', skin={'down': 'port'})

        # Extra induction vanes wrap outside the two moving cassettes. Keep the
        # two long negative spaces open even at maximum pod extension.
        m.use('module_propulsion', s, 2)
        c('ram bridge', 2.82, 2.35, 7.68, 4.81, 1.05, 1.13, 'deep', skin={'south': 'gold'})
        c('induction keel', .82, 6.52, 7.22, .89, 8.58, 2.14, 'deep',
          skin={'south': 'gold', 'down': 'ice'})
        c('induction window', .82, 5.79, 8.35, .49, 5.32, .44, 'ink', skin={'south': 'ice'})
        c('outrigger', 4.95, 5.98, 7.68, 1.08, 9.21, 1.31, 'deep:stripe',
          skin={'up': 'gold', 'east': 'ash'})
        c('trim blade', 4.95, 7.57, 8.41, .68, 8.54, .56, 'ivory',
          skin={'down': 'ice', 'east': 'gold'})
        c('ram intake', 4.95, 1.23, 7.65, 1.35, 1.43, 1.64, 'gold', skin={'south': 'rib', 'up': 'ink'})

        # Square field frame, supported on two short cantilevers, with a
        # suspended central reference mass and open side windows.
        m.use('module_graviton', s, 2)
        c('standoff', 1.11, 5.55, 6.77, .85, 1.73, 5.67, 'indigo', skin={'up': 'bronze'})
        c('field jamb', 3.39, 5.60, 9.49, .87, 5.34, 1.16, 'indigo', skin={'east': 'gold'})
        c('bias strip', 3.39, 5.60, 10.13, .43, 3.25, .28, 'phase', skin={'south': 'lilac'})
        for y in (2.73, 8.47):
            c('pole shoe', 3.39, y, 9.55, 1.28, 1.21, 1.29, 'gold', skin={'south': 'sun'})
            c('pole lead', 1.76, y, 9.44, 2.18, .77, 1.08, 'deep',
              skin={'south': 'lilac', 'west': 'gold'})

    m.use('module_propulsion', 1, 2)
    c('propulsion socket', 0, 9.40, 5.19, 2.67, 1.93, 2.90, 'dark', skin={'down': 'bronze'})
    c('central bus', 0, 5.68, 5.12, 1.73, 6.21, 2.39, 'rib')
    m.use('module_graviton', 1, 2)
    c('gravity socket', 0, 9.47, 4.61, 2.62, 1.70, 1.65, 'indigo', skin={'down': 'gold'})
    c('field port', 0, 9.6, 5.49, 1.28, .94, .52, 'deep', skin={'south': 'port'})
    c('central yoke', 0, 6.61, 4.89, 1.91, 5.02, 2.12, 'rib')
    c('reference mass', 0, 5.60, 9.58, 2.38, 2.38, 1.60, 'gold', (0, 0, 45),
      skin={'south': 'indigo:loop'})
    c('mass window', 0, 5.60, 10.43, 1.17, 1.17, .34, 'phase', (0, 0, 45),
      skin={'south': 'lilac'})
    for s, side in SIDES:
        # The last face of each boss is the actual plasma aperture. Axis and
        # centre are checked against QuantumNozzles and the Bedrock locators.
        for kind, face, x, y, z, w, h, d in (
                ('shoulder_{}_up', 'up', 3.32, -2.21, 2.97, .84, 1.26, .79),
                ('shoulder_{}_front', 'north', 3.68, -1.74, -2.59, .82, .73, 1.12),
                ('waist_{}_out', 'east', 3.29, 8.97, 3.68, 1.02, 1.13, .81),
                ('calf_{}_back', 'south', .19, 7.62, 3.64, .87, .83, 1.14),
                ('calf_{}_down', 'down', 1.19, 9.61, 3.71, .68, 1.40, 1.42)):
            m.use('rcs_locator_' + kind.format(side), s, 2 if 'waist' in kind else 0)
            c('vernier', x, y, z, w, h, d, 'alloy', skin={face: 'port'})


def solar(m, level, mount, nano=False):
    'Three fixed cubes. Remaining cubes swing together around the transverse axle.'
    c = m.cube
    m.use(mount, 1, 2)
    c('collector base', 0, -8.02, 4.97, 2.14, 1.98, 1.21, 'dark', skin={'south': 'alloy'})
    c('mast', 0, -9.19, 5.15, 1.18, 1.68, .84, 'rib')
    c('axle', 0, -9.74, 5.24, 2.71, .65, .72, 'bronze', skin={'south': 'amber'})
    # The Apex crown leaves a clear span of 8.64 between its forward vanes.
    # Narrow all six cells at level III to keep the outer tiles under this span.
    start, spacing, width = (.745, 1.375, 1.28) if level == 3 else (1, 1.64, 1.55)
    span = 2*(start + spacing*(level-1)) + width - .03
    c('cross bar', 0, -9.74, 4.86, span, .51, .56, 'alloy')
    for s, side in SIDES:
        m.use(mount, s, 2)
        for i in range(level):
            x = start + spacing*i
            length = 4.58 - .62*i
            z = 4.89 - length/2
            c('collector frame', x, -9.81, z, width, .42, length, 'bronze',
              skin={'down': 'seal', 'north': 'amber'})
            c('photovoltaic tile', x, -10.02, z, width-.23, .24, length-.28, 'pv',
              skin={'north': 'jade' if nano else 'ice', 'south': 'gold'})
