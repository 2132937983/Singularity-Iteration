# SPDX-License-Identifier: Apache-2.0
"""Flush replacements for the quantum shell. Coordinates are local to the host face."""


def design(panel, apex):
    skin, trim, base, beam = (('deep', 'gold', 'void', 'ice') if apex else
                              ('ivory', 'white', 'deep', 'sky'))
    well = 'phase' if apex else 'ink'
    metal = 'indigo' if apex else 'ash'
    bay = 'quantum_bay_expander'

    def head(unit, side, plate, face, mat):
        depth={'H07':.09,'H02':.115,'H09':.102 if apex else .13,'H11':.094,'H08':.103}.get(plate,0)
        return panel(unit, 'head', 'head', side, plate, face, mat,inset=depth)

    def arm(unit, side, plate, face, mat):
        bone = 'left_arm' if side == 1 else 'right_arm'
        return panel(unit, 'chest', bone, side, plate, face, mat)

    def leg(unit, side, plate, face, mat):
        bone = 'left_leg' if side == 1 else 'right_leg'
        return panel(unit, 'legs' if plate.startswith('L') else 'feet', bone, side, plate, face, mat)

    # Relative to the two full-width helmet castings. Both housings sit in
    # the notch between the visor return and the ear jack. No face lock
    # or front plate changes when the wearer's loadout changes.
    for face in ('east','west'):
        cover='indigo' if apex else 'ivory'
        ceramic='deep' if apex else 'white'
        stop='bronze' if apex else 'ash'
        end='gold' if apex else 'white'
        track='void' if apex else 'ink'
        b=head('ballistic',1,'H01',face,base)
        # Local x is head Z, local y is head Y plus four.
        # The long L-shaped computer is nested just above the side ray.
        # The solo part has a ceramic lid. The dual module uses a wider
        # lower casting with an exposed, keyed return to the upper guide.
        single='!smart_guidance'
        other='smart_guidance'
        b('Computer chassis',-2.68,-3.28,2.70,.92,.132,cover,pair=single)
        b('Closed end',-1.19,-3.31,.28,.84,.125,stop,pair=single)
        b('Duplex lower rail',-2.26,-3.299,3.59,.992,.132,ceramic,pair=other)
        b('Bus riser',-.75,-3.3,.56,.99,.082,stop,z=.132,pair=other)
        b('Bus return',-.75,-3.36,.24,.81,.038,beam,z=.214,pair=other,lamp=True)
        b('Lower spine',-1.7275,-3.12,1.37,.25,.051,stop,z=.132,pair=other)
        # First column is fixed. Mk.II adds a sibling, with a dark physical separator.
        b('Range well',-3.15,-3.28,1.45,.81,.056,track,z=.132)
        b('Range crystal',-3.48,-3.28,.43,.55,.052,metal,z=.188)
        b('Extra crystal',-2.84,-3.28,.43,.55,.052,metal,z=.188,mk=2)
        b('Range cursor',-3.48,-3.08,.38,.21,.028,beam,z=.240,move=(0,-.40,0),lamp=True)
        b('Second channel',-2.84,-3.08,.38,.21,.028,beam,z=.240,move=(0,-.40,0),lamp=True,mk=2)
        b('Timing rib',-1.875,-3.47,.84,.22,.076,metal,z=.132)
        if apex:
            b('Crystal cradle',-3.15,-2.57,1.45,.46,.115,'indigo')
            b('Ferrule',-3.15,-2.57,1.09,.203,.066,'deep',z=.115)
        g=head('smart_guidance',1,'H02',face,skin)
        # Upper rail is cut into the cap. It shares the same width and the
        # same rear contact as the computer only when both units are fitted.
        # Account for the 0.05-pixel cap offset on Z.
        single='!ballistic'
        other='ballistic'
        g('Servo seat',-2.21,.065,3.59,.99,.026,cover,pair=single)
        g('Servo cover',-3.76,.07,.47,.98,.038,stop,z=.026,pair=single)
        g('Duplex upper rail',-2.21,.10,3.59,1.05,.026,ceramic,pair=other)
        g('Shared socket',-.70,.10,.56,1.05,.037,stop,z=.026,pair=other)
        g('Power jumper',-.70,.22,.24,.81,.034,beam,z=.063,pair=other,lamp=True)
        g('Front closure',-3.76,.10,.48,1.05,.047,end,z=.026,pair=other)
        g('Guidance track',-2.25,-.048,2.49,.435,.029,track,z=.026)
        g('Follower',-1.32,-.048,.55,.416,.026,metal,z=.055,move=(-1.84,0,0))
        g('Sensor seam',-1.32,-.048,.33,.235,.020,beam,z=.081,move=(-1.84,0,0),lamp=True)
        g('Return track',-2.25,.36,2.49,.215,.03,metal,z=.026,mk=2)
        g('Counterweight',-3.15,.36,.57,.214,.027,end,z=.056,mk=2,move=(1.84,0,0))

    # The two ear receivers share one datum line. Their moving reticles
    # sit inside the old ear caps. Coupling replaces the two small stops
    # with flush conductor rails on either side of the helmet.
    relief = .72 if apex else 1.
    edge = 'indigo' if apex else 'alloy'
    lens = 'ink' if apex else 'wave'
    pin = .32 if apex else .47

    p = head('entity_esp', 1, 'H09', 'east', well)
    p('focus track', -.28, -.06, 1.42, .91, .047*relief, base)
    p('focus shoe', -.28, -.17, .86, .46, .041*relief, edge,
      z=.042*relief, move=(0, .28, 0))
    p('pupil', -.28, -.17, pin, .21, .033*relief, beam, z=.078*relief,
      lamp=True, move=(0, .28, 0))
    p('range baseline', .77, -.08, .37, 1.17, .073*relief, edge)
    p('near gate', .75, -.22, .45, .35, .037*relief, lens, z=.067*relief, mk=2)
    p('focus stop', .71, .99, .48, .27, .052*relief, base, pair='!behavior_predictor')
    p('parallax bridge', -.02, .68, 1.92, .27, .064*relief, edge, pair='behavior_predictor')
    p('link pin', -.28, .68, .29, .21, .032*relief, beam, z=.059*relief,
      pair='behavior_predictor', lamp=True)

    p = head('behavior_predictor', -1, 'H09', 'east', well)
    for i, x in enumerate((-.75, 0, .75)):
        h = (.58, 1.06, .82)[i] if apex else .55+.29*i
        p('timing slot', x, .4-h/2, .46, h, .046*relief, base)
        p('lead slider', x, .71-h, .35, .27, .042*relief,
          beam if i == 1 else edge, z=.041*relief, move=(0, -.16, 0), lamp=i == 1)
    p('second timebase', -.75, -.57, .55, .27, .061*relief, edge, mk=2)
    p('clock stop', -.75, .99, .49, .27, .052*relief, base, pair='!entity_esp')
    p('clock line', 0, .68, 1.94, .27, .064*relief, edge, pair='entity_esp')
    p('clock tap', 0, .66, .29, .21, .032*relief, beam, z=.059*relief,
      pair='entity_esp', lamp=True)

    def repair(p):
        # Two ceramic edges close on the seam. Mk II grows a second
        # transverse stitch in each half of the same coating.
        for s in (-1, 1):
            reach = 1.64 if p.h < 1.6 else p.w
            x = s*(reach*.21)
            y = .15*s if apex else 0
            p('ceramic seam', x, y, reach*.34, .34, .033, metal)
            p('closing edge', x, y, .48, .31, .037, beam, z=.033,
              move=(-s*(abs(x)-.28), 0, 0), lamp=True)
            p('cross stitch', s*(reach*.24), y-.33*s, .46, .26, .064, trim, mk=2)
        if apex:
            p('seam key', 0, .48, .84, .28, .061, trim)

    def warning(p):
        p('blast vane', 0, -.85, p.w-.5, .59, .22, trim)
        p('timer', 0, .12, .55 if apex else .84, 1.25, .19, beam, lamp=True)
        if apex:
            for s in (-1, 1):
                p('shutter', s*.92, .12, .49, 1.22, .15, trim, move=(-.16*s, 0, 0))
        p('detonator pin', 0, 1.15, .63, .44, .26, beam, move=(0, -.14, 0), lamp=True)

    def meter(p):
        x = .265 if p.w < 2.5 else 0
        gap = .51 if p.w < 2.5 else .86
        for s in (-1, 1):
            p('inductor', x + s*gap, -.23, .39, .96, .21, trim)
        p('pickup', x, .49, 2*gap+.28, .37, .19, beam, lamp=True)
        if apex:
            p('shunt', x, (-.79 if p.w < 2.5 else -.55), 2*gap+.08, .26, .16, metal, z=.065)
        p('tap', x, -.39, .47, .5, .23, beam, mk=2, move=(0, .29, 0), lamp=True)

    # Keep the top of the nape clasp free for the collector hinge.
    # Its three small contour steps sit below the hinge even in full travel.
    p = head('holomap', 1, 'H04', 'south', well)
    heights = (.94, .65, .42) if apex else (.64, 1.12, .48)
    for i, x in enumerate((-.68, 0, .68)):
        h = heights[i]
        p('contour', x, .56-h/2, .52, h, (.043+.012*i)*relief, edge if i == 1 else base)
    p('map rail', 0, .84, 1.94, .22, .041*relief, base)
    p('map contact', .67, -.16, pin, .24, .065*relief, beam, move=(0, -.44, 0), lamp=True)
    p('altitude index', -.68, -.7, .51, .27, .081*relief, edge, mk=2)

    # A short telltale above the right receiver. Two guards retract
    # along a recessed channel, leaving the front of the visor untouched.
    p = head('blast_warning', -1, 'H08', 'east', base + ':bolt')
    p('Warning recess',-1.30,-2.215,1.18,.447,.024,track)
    p('Alarm line',-1.30,-2.215,.48,.25,.031,beam,z=.024,lamp=True)
    for sign in (-1,1):
        p('Warning shutter',-1.30+sign*.17,-2.215,.306,.388,.035,metal,
          z=.055,move=(sign*.244,0,0))

    p = head('self_repair', 1, 'H06', 'south', skin + ':register')
    for s in (-1, 1):
        x = s*.56
        y = s*.09 if apex else 0
        p('bond seam', x, y, .95, .28, .028, metal)
        p('bond front', x, y, .31, .18, .023, beam, z=.025,
          move=(-s*.35, 0, 0), lamp=True)
        p('cross bond', .76*s, y-.35*s, .33, .32, .036, metal, mk=2)

    # Both neck stops sit partly under H03. Keep the contacts outboard.
    p = head('grid_telemetry', 1, 'H07', 'south', base)
    for s in (-1, 1):
        p('pickup jaw', .26+s*.44, -.24, .28, .79, .054*relief, edge)
    p('induction tap', .26, .41, pin, .23, .064*relief, beam, lamp=True)
    p('voltage probe', .26, -.39, .37, .4, .075*relief, metal, mk=2, move=(0, .34, 0))

    p = head(bay, -1, 'H07', 'south', base)
    for y in (-.58, .34):
        p('drawer cut', .23, y, 1.02, .31, .049*relief, edge)
    p('bay key', .53, -.12, pin, .19, .053*relief, beam, lamp=True)

    # Move both air valves around the corner. Their shutters sit below
    # the outside surface of the side guard, leaving the entire jaw intact.
    for s in (-1,1):
        p = head('toxin_filter',s,'H11','east',skin+':stair')
        p('Inlet',-.69,.03,2.44,1.73,.028,base)
        for d in (-1,1):
            p('Ceramic damper',-.69,.03+d*.56,2.19,.41,.034,metal if apex else 'ash',
              z=.028,move=(0,-d*.21,0))
            p('Carbon strip',-.67,.03+d*.56,1.46,.18,.026,skin,z=.062,move=(0,-d*.21,0),mk=2)
        p('Pressure switch',-1.22,.03,.62,.19,.032,beam,z=.028,lamp=True)

    # The field emitters follow the two clavicle plates. The central slit
    # and the Eclipse sight cage remain visible at full travel.
    p = panel('deflector', 'chest', 'body', 1, 'T11', 'north', skin + ':ribplate')
    p('load spreader', .07, .19, 1.22, 1.97, .18, base)
    for i in range(3):
        p('shield scale', .06, (-.508+i*.703 if apex else -.98+i*.95), 3.25-.76*i, .63, .14+i*.04, trim if i == 0 else metal,
          z=.034, move=(0, 0, .12-.035*i))
    p('deflector axis', .07, .18, .55, 2.09, .16, beam, z=.235, lamp=True)
    if apex:
        p('shield umbo', .07, .16, 1.08, .65, .09, trim, z=.31)
    p('secondary field', 1.53, .49, .45, 1.21, .17, beam, mk=2, lamp=True)
    p = panel('phase_modulator', 'chest', 'body', -1, 'T11', 'north', metal + ':register')
    for s in (-1, 1):
        p('phase rail', .02+s*.79, (.116 if apex else 0)-.14*s, .76, 1.702 if apex else 2.37, .21, trim, move=(0, (.34 if apex else .39)*s, 0))
        p('wave guide', .02+s*.79, (.116 if apex else 0)-.14*s, .49, 1.48, .15, 'lilac',
          z=.21, move=(0, (.34 if apex else .39)*s, 0), lamp=True)
    p('offset reference', .02, .20, .54, 1.75, .23, beam, mk=2, lamp=True)

    warning(arm('blast_warning', -1, 'A06', 'east', metal))
    p = arm('threat_sensor', 1, 'A06', 'east', skin + ':register')
    if apex:
        p('direction hood', 0, -1.19, 3.17, .6, .22, trim)
    p('watch rail', 0, 0, p.w-.6, 1.46, .13, base)
    p('sweeping pupil', -.84, 0, .84, 1.07, .24, beam, z=.13, move=(1.68, 0, 0), lamp=True)
    for s in (-1, 1):
        p('azimuth index', s*1.22, 1.04, .51, .44, .24, trim)

    def drain(p):
        # Water sheds in the direction of the scale overlap.
        for i in range(3):
            y = (i-1)*.75
            p('repellent band', 0, y, 3.1-.52*i, .49, .054, skin)
            p('flow mark', (.78-.23*i if apex else 0), y, .55, .3, .043, beam,
              z=.054, move=(0, .13, 0), lamp=True)
            p('capillary', -1.09+.18*i, y, .38, .36, .048, trim, z=.054, mk=2)

    def processor(p):
        p('substrate', 0, 0, 2.8, 2.26, .12, base)
        for y in (-.66, .66):
            p('contact comb', 0, y, 3.14, .43, .19, trim, z=.1)
        p('die', 0, 0, 1.62, 1.59, .21, metal, z=.12)
        p('logic', 0, 0, .59 if apex else .83, 1.15 if apex else .83, .11, beam, z=.33, lamp=True)
        for s in (-1, 1):
            p('link socket', s*1.12, 0, .46, 1.16, .15, beam, z=.21,
              pair='entanglement_relay', lamp=True)

    def relay(p):
        for s in (-1, 1):
            p('transceiver', s*.86, -s*.32, 1.35, .91 if apex else .99, .19, trim)
            p('link pulse', s*.86, -s*.32, .71, .69, .16, beam, z=.19, lamp=True)
        p('crossbar', 0, 0, 1.26, .72, .17, metal, z=.12, pair='compute_core')
        p('data bus', 0, 0, 1.17, .39, .14, beam, z=.29, pair='compute_core', lamp=True)

    drain(arm('hydrophobic', 1, 'A11', 'north', metal))
    repair(arm('self_repair', -1, 'A11', 'north', skin))
    processor(arm('compute_core', 1, 'A12', 'east', skin))
    relay(arm('entanglement_relay', -1, 'A12', 'east', well))

    def jump(p):
        # A split launch ring closes on a reserve feed when the capacitor
        # is fitted. The reference stud stays fixed as the two gates open.
        for s in (-1, 1):
            travel = (s*.26, 0, 0)
            p('jump gate', s*1.06, 0, .58, 2.72 if apex else 2.5, .22, trim, move=travel)
            p('phase slit', s*1.06, 0, .39, 1.43, .14, 'lilac', z=.22, lamp=True, move=travel)
        p('aim stud', 0, 0, .62, .64, .32, beam, lamp=True)
        p('return stud', 0, -.84, .53, .51, .26, beam, mk=2, lamp=True)
        p('reserve bus', 0, .91, 2.39, .46, .13, metal, z=.08, pair='coherence_capacitor')
        p('charge tap', 0, .9, 1.19, .36, .17, beam, z=.21, pair='coherence_capacitor', lamp=True)

    def reserve(p):
        for s in (-1, 1):
            p('cell', s*.95, 0, 1.04, 2.76, .16, skin)
            p('terminal', s*.95, (1.11 if apex else s*1.11), .82, .49, .13, trim, z=.16)
            p('charge', s*.95, (-.24 if apex else -.24*s), .46, 1.62, .18, beam, z=.16, lamp=True)
        p('coupler', 0, .09, 1.48, .68, .22, trim, z=.08, pair='phase_jump_drive')
        p('discharge line', 0, .09, 1.2, .37, .14, beam, z=.30, pair='phase_jump_drive', lamp=True)

    def probe(p):
        # The foot version is a shallow edge contact. The thigh has room
        # for the seismic driver and its reference geophone.
        if p.h < 2:
            p('shoe', -.6, 0, 2.45, .65, .17, metal)
            p('striker', -.5, -.09, .79 if apex else 1.02, .61, .22, beam, z=.117, move=(0, .21, .04), lamp=True)
            p('echo pin', 1.49, 0, .69, .73, .26, trim, mk=2)
            p('sample lead', .68, .09, .83, .4, .21, beam, z=.1, pair='resonance_field', lamp=True)
        else:
            p('hammer casing', 0, -.89, 2.63, 1.24, .19, skin)
            p('probe rod', 0, -.01, .81, 1.95, .2, trim, z=.12, move=(0, .35, 0))
            p('ground contact', 0, .98, 2.12 if apex else 1.8, .61, .17, beam, z=.22, move=(0, .35, 0), lamp=True)
            p('geophone', 1.17, -.02, .62, 1.15, .18, beam, z=.12, mk=2, lamp=True)
            p('field tap', -1.16, .24, .57, 1.54, .24, trim, z=.08, pair='resonance_field')

    def fork(p):
        if p.h < 2:
            for s in (-1, 1):
                p('toe resonator', s*1.24, 0, 1.08 if apex else 1.3, .72, .21, trim)
                p('impact node', s*1.24, 0, .65, .48, .15, beam, z=.125, move=(0, .09, .06), lamp=True)
            p('radial node', 0, .16, .66, .42, .22, 'lilac', mk=2, lamp=True)
            p('frequency bus', 0, -.28, 1.63, .32, .12, metal, z=.1, pair='ore_scanner')
        else:
            p('tuning fork', 0, -1.2, 2.98, .56, .17, trim)
            for s in (-1, 1):
                p('tine', s*1.08, 0, .68, 2.39, .18, metal, z=.08, move=(-s*.14, 0, 0))
                p('antinode', s*1.08, 1.16, 1.04 if apex else .82, .78, .19, 'lilac', z=.16,
                  move=(-s*.14, 0, .05), lamp=True)
            p('pickup', 0, -.25, .5, 1.23, .27, trim, mk=2)
            p('echo rail', 0, .95, 1.96, .47, .13, beam, z=.09, pair='ore_scanner', lamp=True)

    jump(leg('phase_jump_drive', 1, 'L03', 'north', well))
    reserve(leg('coherence_capacitor', 1, 'L07', 'east', metal))
    probe(leg('ore_scanner', 1, 'L04', 'south', base))
    fork(leg('resonance_field', -1, 'L04', 'south', well))
    meter(leg('grid_telemetry', 1, 'L05', 'east', metal))
    repair(leg('self_repair', 1, 'L06', 'south', skin))
    drain(leg('hydrophobic', -1, 'L03', 'north', metal))
    processor(leg('compute_core', -1, 'L07', 'east', skin))
    relay(leg('entanglement_relay', -1, 'L06', 'south', well))
    p = leg('kinetic_generator', -1, 'L05', 'east', base)
    for s in (-1, 1):
        p('crank', s*1.06, 0, .79, 1.46 if apex else 1.32, .18, trim)
    p('tie rod', 0, -.32, 2.4, .44, .16, metal, z=.106, move=(0, .61, .04))
    p('eccentric', 0, -.32, .62, .58, .13, beam, z=.25, move=(0, .61, .04), lamp=True)
    p('flywheel', 1.15, .13, .55, .61, .21, beam, z=.155, mk=2, lamp=True)

    jump(leg('phase_jump_drive', -1, 'F09', 'east', well))
    reserve(leg('coherence_capacitor', 1, 'F09', 'east', metal))
    probe(leg('ore_scanner', -1, 'F04', 'north', skin))
    fork(leg('resonance_field', 1, 'F04', 'north', metal))
    repair(leg('self_repair', 1, 'F06', 'south', base))

    # The three remaining expansion shutters.
    p = panel(bay, 'chest', 'body', 1, 'T05', 'north', base)
    for s in (-1, 1):
        p('belt tray', s*.99, 0, .74, 1.19, .16, metal)
        p('latch', s*.99, 0, .48, .51, .15, beam, z=.16, lamp=True)
    p = leg(bay, -1, 'L08', 'north', metal)
    for s in (-1, 1):
        p('knee drawer', 1.43*s, 0, .88, 1.98, .17, skin)
        p('latch', 1.43*s, -.35, .56, .56, .15, beam, z=.17, lamp=True)
    p = leg(bay, -1, 'F06', 'south', base)
    for s in (-1, 1):
        p('heel cassette', (-1.18 if s < 0 else .02), 0, 1.08, .98, .039, metal)
        p('latch', (-1.18 if s < 0 else .02), 0, .69, .41, .045, beam, z=.039, lamp=True)
