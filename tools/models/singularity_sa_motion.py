#!/usr/bin/env python3
"""Motion of the singularity blade's slash art (0.1.11.242, R4): combostate/singularity_horizon.vmd and _pl.vmd.

    python3 tools/models/singularity_sa_motion.py

The poses and the format are those of nano_sa_motion.py. The cut goes straight up and the blade stays raised while the
black hole pulls; after the click the wielder braces, and the burst pushes them back.
"""
import nano_sa_motion as m

# ticks: cut 5 to 7, raised until 18, sheathed (the click) at 26, the burst at 39, rest at 52
CUT, RAISED, SHEATHE, CLICK, BURST, END = 5, 7, 18, 26, 39, 52

LOW = dict(m.READY, crouch=2.6, lean=0.44, turn=0.7, stride=0.7)
DRAWN = dict(LOW, h=(0.6, 7.4, -6.4), tip=(0.55, -0.6, -0.6), edge=(-0.5, 0.35, -0.8), turn=0.35, lean=0.36)
AHEAD = dict(LOW, h=(-1.6, 10.6, -6.2), tip=(0.05, 0.3, -0.95), edge=(-0.15, 0.94, 0.3), turn=-0.1, lean=0.2, crouch=1.6)
HIGH = dict(LOW, h=(-3.4, 15.4, -2.6), tip=(-0.08, 0.96, 0.28), edge=(-0.05, -0.28, 0.96), turn=-0.3, lean=0.02, crouch=0.5, stride=0.6, head=-0.2)
BRACE = dict(m.SHUT, crouch=2.6, lean=0.3, stride=0.75)
RECOIL = dict(m.SHUT, crouch=1.4, lean=-0.06, stride=0.8, head=-0.1)

KEYS = [(0, m.REST, m.line), (3, LOW, m.out), (CUT-0.4, LOW, m.line), (CUT+0.3, m.held(DRAWN), m.line),
        (CUT+0.95, m.held(AHEAD), m.line), (RAISED-0.2, m.held(HIGH), m.out), (SHEATHE, m.held(HIGH), m.line),
        (SHEATHE+2, m.held(m.TURN), m.smooth), (SHEATHE+3.6, m.MOUTH, m.smooth), (CLICK-0.8, m.LAST, m.out),
        (CLICK, m.SHUT, m.into), (CLICK+5, BRACE, m.smooth), (BURST, BRACE, m.line), (BURST+1.4, RECOIL, m.out),
        (BURST+5, BRACE, m.smooth), (END, m.REST, m.smooth)]

if __name__ == "__main__":
    m.generate("singularity_horizon", KEYS)
