# SPDX-License-Identifier: Apache-2.0
"""Nanosuit inlays. Coordinates are local model pixels on the replacement face."""


def timer(p):
    # The elapsed bar wraps the corner of the existing arm plate or ear receiver.
    w, h = p.w, p.h
    p('Fuse track', -.32*w, 0, .18*w, .76*h, .18, 'gunmetal')
    p('Minute hand', -.06*w, -.12*h, .18*w, .48*h, .23, 'jade', lamp=True)
    p('Second hand', .16*w, .03*h, .18*w, .24*h, .22, 'jade', lamp=True)
    p('Stop', .35*w, -.22*h, .14*w, .26*h, .14, 'graphite')


def cells(p):
    # The same bus splits into two separately metered banks inside the Mk.II shell.
    w, h = p.w, p.h
    for i in (-1, 1):
        p('Electrode', i*.27*w, .15*h, .29*w, .48*h, .19, 'gunmetal')
    p('Common bus', 0, -.25*h, .78*w, .26*h, .16, 'jade', lamp=True, mk=1)
    for i in (-1, 1):
        p('Isolated bus', i*.24*w, -.25*h, .34*w, .26*h, .24, 'jade', lamp=True, mk=2)


def repair(p, x=0, size=None, y=0):
    # Exposed stitch line flanked by the two halves of a repair clamp.
    w, h = size or (p.w, p.h)
    p('Resin channel', x, y, .20*w, .82*h, .042, 'jade', lamp=True)
    for i in (-1, 1):
        p('Stitch', x+i*.25*w, y, .24*w, .19*h, .052, 'jade', lamp=True)
        p('Return path', x+i*.27*w, y+i*.29*h, .26*w, .22*h, .032, 'malachite', mk=2)


def collector(p, x, y, w, h):
    # Put the active film between the crown rails. Leave the rear solar hinges free.
    for i in (-1, 1):
        p('Photovoltaic field', x+i*.26*w, y, .43*w, .94*h, .078, 'solar', mk=1)
        for j in (-1, 1):
            p('Split photovoltaic field', x+i*.26*w, y+j*.255*h, .43*w, .435*h, .088, 'solar', mk=2)
    p('Collector spine', x, y, min(.48, .075*w), .69*h, .106, 'jade', lamp=True)


def sheds(p):
    # Stagger the weirs. The second level closes the gaps on the return side.
    w, h = p.w, p.h
    for i in (-1, 1):
        p('Runoff lip', i*.18*w, i*.25*h, .54*w, .19*h, .060, 'graphite')
        p('Capillary', -i*.31*w, i*.25*h, .26*w, .19*h, .032, 'gunmetal', mk=2)
    p('Waterline', 0, 0, .42*w, .16*h, .042, 'jade', lamp=True)


def helmet(panel):
    def head(key, side, host, face, mat='joint'):
        depth={'H07':.165,'H09':.15,'H11':.165,'H02':.115}.get(host,0)
        return panel(key, 'head', 'head', side, host, face, mat,inset=depth)

    p = head('blast_warning', 1, 'H09', 'east', 'graphite')
    p('Alarm pocket', 0, -.22, 1.87, .57, .079, 'joint')
    p('Warning lamp', .34, -.22, .55, .31, .037, 'jade', z=.079, lamp=True)
    p('Safety grille', -.43, -.22, .52, .28, .041, 'gunmetal', z=.079)
    p = head('micro_capacitor', -1, 'H07', 'south', 'joint:vent')
    for i in (-1,1):
        p('Charge bank', .21+.36*i, -.05, .59, 1.62, .089, 'graphite')
        p('Cell line', .21+.36*i, .27, .41, .38, .054, 'jade', z=.089, lamp=True)
        p('Upper bank', .21+.36*i, -.34, .41, .38, .054, 'jade', z=.089,lamp=True,mk=2)
    repair(head('self_repair', 1, 'H11', 'east', 'graphite'), -.98, (1.92, 1.93), -.64)
    collector(head('solar_skin', 1, 'H02', 'up', 'carbon:cap'), 0, -1.86, 5.32, 4.54)

    p = head('jammer', -1, 'H06', 'south', 'carbon:register')
    for i in (-1,1):
        p('Split antenna', .72*i, -.06, .39, 1.96, .12, 'graphite')
        p('Second aerial', .23*i, -.35, .25, 1.37, .092, 'joint', mk=2)
    p('RF feed', 0, .81, .58, .31, .10, 'jade', lamp=True)

    # Two rear shields draw apart before the central emitter clears the port.
    p = head('recon_cloud', 1, 'H06', 'south', 'joint')
    p('Launch bed',0,0,1.47,2.48,.055,'gunmetal')
    p('Scout',0,-.13,.58,1.37,.034,'malachite',z=.055)
    p('Launch line',0,.37,.4,.22,.027,'jade',z=.089,lamp=True)
    for i in (-1,1):
        p('Sliding shield',.48*i,0,.90,2.78,.081,'carbon',z=.124,move=(i*.51,0,0))
        p('Guide pin',.49*i,-.96,.38,.25,.039,'graphite',z=.205,move=(i*.51,0,0),mk=2)

    # Keep the lower cheek intakes clear. The valve and filter
    # cassette occupy the opposite cheek to the self-repair seam.
    p = head('toxin_filter', -1, 'H11', 'east', 'graphite:stair')
    p('Air well', -.69, .09, 2.59, 2.41, .04, 'joint')
    for i in (-1,1):
        p('Seal vane', -.69, .05+i*.71, 2.02, .59, .073, 'gunmetal',z=.04, move=(0,-i*.24,0))
        p('Carbon grid', -.56, .05+i*.71, 1.24, .21, .032, 'graphite',z=.113,move=(0,-i*.24,0),mk=2)
    p('Air gauge', -.77, .05, 1.01, .26, .048, 'jade',z=.04,lamp=True)


def arms(panel):
    timer(panel('blast_warning', 'chest', 'left_arm', 1, 'A14', 'south', 'cell'))
    repair(panel('self_repair', 'chest', 'left_arm', 1, 'A12', 'east', 'graphite'))
    collector(panel('solar_skin', 'chest', 'left_arm', 1, 'A05', 'up', 'carbon'), .95, 0, 3.12, 4.84)

    p = panel('threat_sensor', 'chest', 'right_arm', -1, 'A06', 'east', 'carbon')
    p('Rangefinder hood', 0, -.98, 4.83, .78, .28, 'graphite')
    for i in (-1, 1):
        p('Receiver ear', i*1.96, .21, .91, 1.32, .17, 'joint')
    p('Tracking slit', 0, .13, 2.52, .83, .18, 'jade', lamp=True)
    p('Gimbal', 0, 1.04, 2.53, .62, .22, 'gunmetal')

    p = panel('emp_emitter', 'chest', 'right_arm', -1, 'A12', 'east', 'joint')
    for i in (-1, 1):
        p('Pole shoe', 1.47*i, -.40, 1.05, 1.64, .30, 'gunmetal', move=(.39*i, 0, 0))
        p('Flux return', 1.61*i, .94, 1.05, .73, .16, 'graphite')
        p('Secondary coil', .65*i, -.30, .52, 1.75, .14, 'malachite', mk=2)
    p('Arc gap', 0, -.23, .54, 1.83, .19, 'jade', lamp=True)
    p('Magnetic yoke', 0, 1.03, 1.88, .56, .20, 'graphite')

    p = panel('kinetic_mesh', 'chest', 'left_arm', 1, 'A06', 'east', 'joint')
    for i in (-1, 1):
        p('Tension bar', 0, 1.13*i, 4.84, .63, .23, 'graphite')
        p('Strut', 2.05*i, 0, .73, 1.32, .17, 'gunmetal')
        p('Damper', .58*i, 0, .87, 1.25, .22, 'jade', lamp=True, mk=2)
    p('Damper', 0, 0, 1.27, 1.31, .19, 'jade', lamp=True, mk=1)


def trunk(panel):
    # Twin air intakes route coolant into a common bank of three hinged exchangers.
    # The last 1.1 px of B05 are already underneath the upper B07 lip.
    for side in (-1, 1):
        p = panel('thermoregulator', 'chest', 'body', side, 'B05', 'south', 'joint')
        p('Inlet', -.92, -.52, .63, 1.20, .24, 'graphite')
        p('Header', .40, -.94, 1.72, .50, .22, 'gunmetal')
        p('Thermistor', .07, -.27, .72, .61, .16, 'jade', lamp=True)
        p('Bypass', .95, -.12, .58, .90, .22, 'malachite', mk=2)
        p('Blind cap', -.92, .43, .63, .42, .19, 'gunmetal', pair='!heat_sink_fins')
        p('Supply line', -.92, .43, .63, .42, .37, 'jade', pair='heat_sink_fins', lamp=True)
        for i in range(3):
            p = panel('heat_sink_fins', 'chest', 'body', side, f'B07#{i}', 'south', 'joint')
            lip = p.w/2-.08
            hinge = (34, -.435, 0)
            p('Radiator vane', (lip-.37)/2, -.02, lip+.37, .83, .17, 'gunmetal', turn=hinge, mk=1)
            for j in (0, 1):
                p('Split vane', -.37+(j+.5)*(lip+.37)/2, -.02, (lip+.37)/2-.065, .83,
                  .19, 'brushed' if j else 'graphite', turn=hinge, mk=2)
            p('Coolant tracer', -.84, .04, .58, .50, .14, 'jade', lamp=True, pair='!thermoregulator')
            p('Coupled manifold', -.84, 0, .58, 1.03, .27, 'jade', lamp=True, pair='thermoregulator')

    # A continuous local bus runs between the two abdominal scales once paired.
    p = panel('optical_camo', 'chest', 'body', 1, 'T09', 'north', 'joint')
    for i in (-1, 1):
        p('Iris blade', 1.31*i, -.14*i, 1.44, .73, .23, 'gunmetal')
        p('Prism', .70*i, .41*i, .46, .29, .11, 'malachite', mk=2)
    p('Optical slit', 0, -.22, .71, .48, .17, 'jade', lamp=True)
    p('Optical link', 0, .46, .54, .82, .19, 'malachite', pair='thermal_camo')
    p = panel('thermal_camo', 'chest', 'body', 1, 'T09#1', 'north', 'cell')
    for i in (-1, 1):
        p('Heat shunt', 1.18*i, -.27, 1.36, .47, .19, 'graphite')
        p('Cold junction', 1.18*i, .29, 1.36, .43, .15, 'gunmetal', mk=2)
    p('Cold spot', 0, .24, .76, .52, .20, 'jade', lamp=True)
    p('Return link', 0, -.40, .54, .65, .22, 'jade', pair='optical_camo', lamp=True)

    cells(panel('micro_capacitor', 'chest', 'body', -1, 'B08', 'south', 'cell'))
    sheds(panel('hydrophobic', 'chest', 'body', 1, 'T14', 'north', 'joint'))


def legs(panel):
    # Quadriceps contract towards the femur. The generator takes its motion through
    # the top of the kneecap, across the step in depth between L03 and L08.
    for side, bone in ((1, 'left_leg'), (-1, 'right_leg')):
        p = panel('myofiber', 'legs', bone, side, 'L03', 'north', 'joint')
        for i in (-1, 1):
            p('Fibre pack', .81*i, 0, .66, 1.99, .20, 'malachite', move=(.19*i, 0, 0))
            p('Sheath', 1.63*i, 0, .49, 1.99, .15, 'graphite', mk=2)
            p('Sliding ferrule', 0, 1.31*i, 3.38, .36, .25, 'gunmetal', move=(0, -.09*i, 0))
        p('Tendon', 0, 0, .55, 2.05, .17, 'jade', lamp=True)
        p('Drive cleat', -.07, 1.63, .72, .22, .22, 'jade', lamp=True, pair='kinetic_generator')
        p = panel('kinetic_generator', 'legs', bone, side, 'L08', 'north', 'joint')
        p('Coil', -.96, 0, .78, 1.97, .24, 'graphite')
        p('Armature', -.06, -.36, .62, .72, .26, 'jade', lamp=True, move=(0, .87, 0))
        p('Brush', .57, -.04, .46, 1.89, .13, 'gunmetal', mk=2)
        p('Guide', -.06, -.99, .70, .35, .16, 'malachite', pair='myofiber')
        p = panel('kinetic_generator', 'legs', bone, side, 'L08', 'up', 'graphite')
        p('Transfer shoe', -.06, -.49, .72, .50, .278, 'gunmetal', pair='myofiber')

    repair(panel('self_repair', 'legs', 'left_leg', 1, 'L07', 'east', 'graphite'))
    sheds(panel('hydrophobic', 'legs', 'right_leg', -1, 'L07', 'east', 'joint'))
    cells(panel('micro_capacitor', 'legs', 'right_leg', -1, 'L04', 'south', 'joint'))

    # The leg coolers fit between the rear latch and the top of the boot. Leave
    # the bottom .25 clear of its braking plate, even with the vanes deployed.
    for side, bone in ((1, 'left_leg'), (-1, 'right_leg')):
        p = panel('heat_sink_fins', 'legs', bone, side, 'L06', 'south', 'joint')
        for y in (-.53, .24):
            p('Heat vane', .24, y, 2.54, .60, .14, 'graphite', turn=(29, y-.30, 0))
            p('Return', 1.89, y, .49, .48, .21, 'gunmetal', mk=2)
        p('Thermal path', -1.51, -.13, .61, 1.32, .13, 'jade', lamp=True)


def boots(panel):
    cells(panel('micro_capacitor', 'feet', 'right_leg', -1, 'F10', 'south', 'cell'))
    repair(panel('self_repair', 'feet', 'left_leg', 1, 'F08', 'north', 'graphite'), size=(3.5, 3.04))
    for side, bone in ((1, 'left_leg'), (-1, 'right_leg')):
        # Feathered toe pads drop as a unit. The segmented contact film stays
        # within the outsole footprint, clear of the adjacent boot at rest.
        p = panel('gecko_setae', 'feet', bone, side, 'F04', 'north', 'joint')
        for i in (-1, 0, 1):
            p('Toe pad', i*1.13, -.06, .74, .73, .13, 'graphite' if i else 'jade',
              move=(0, .15, 0), lamp=not i)
        p = panel('gecko_setae', 'feet', bone, side, 'F03', 'down', 'joint')
        for i in (-1, 0, 1):
            x = .32+i*1.18
            p('Grip pad', x, -2.09+.37*abs(i), .85, 2.49, .046, 'malachite')
            p('Climbing pad', x, .14+.32*abs(i), .83, .98, .054, 'graphite', mk=2)
        p('Heel pad', .31, 2.48, 3.22, 1.69, .044, 'graphite:tread')

        # The travel of both pressure plates stops short of the central bladder.
        p = panel('shock_gel', 'feet', bone, side, 'F09', 'east', 'joint')
        for i in (-1, 1):
            p('Pressure plate', 0, 1.43*i, 3.72, .69, .31, 'gunmetal', move=(0, -.32*i, 0))
            p('Rebound damper', i*1.53, 0, .51, 1.20, .16, 'malachite', mk=2)
        p('Gel chamber', 0, 0, 2.22, 1.13, .21, 'jade', lamp=True)
        p = panel('shock_gel', 'feet', bone, side, 'F03', 'east', 'joint')
        p('Forefoot gel', -1.76, -.02, 3.54, .48, .09, 'malachite')
        p('Heel chamber', 2.12, -.02, 2.77, .48, .12, 'jade', lamp=True)
        p('Rebound valve', .37, -.02, .51, .48, .15, 'gunmetal', mk=2)
        p = panel('shock_gel', 'feet', bone, side, 'F06', 'south', 'joint')
        for i in (-1, 1):
            p('Heel plunger', .31, .52*i, 3.19, .34, .17, 'graphite', move=(0, -.12*i, 0))
        p('Heel seal', .31, 0, 2.68, .39, .13, 'malachite')


def design(panel):
    helmet(panel)
    arms(panel)
    trunk(panel)
    legs(panel)
    boots(panel)
