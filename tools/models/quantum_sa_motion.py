#!/usr/bin/env python3
"""Motion of the quantum blade's slash art (0.1.11.241, R3): assets/mio_icif/combostate/quantum_paths.vmd and _pl.vmd.

    python3 tools/models/quantum_sa_motion.py

The poses and the format are those of nano_sa_motion.py; this cut rises from the left hip over the right shoulder. The
echoes the client draws are copies of the wielder, so this is their motion too.
"""
import nano_sa_motion as m

# ticks: ready at 3, the paths open; cut 10 to 12, still until 19, sheathed (the click) at 25, held until 32, rest at 42
CUT, STILL, SHEATHE, CLICK, HELD, END = 10, 12, 19, 25, 32, 42

LOW = dict(m.READY, crouch=2.8, lean=0.42, turn=0.85)
DRAWN = dict(LOW, h=(0.6, 8.0, -6.2), tip=(0.9, -0.3, -0.3), edge=(-0.35, 0.2, -0.95), turn=0.4, lean=0.34)
AHEAD = dict(LOW, h=(-1.8, 10.4, -6.0), tip=(0.1, 0.35, -0.95), edge=(-0.7, 0.75, 0.1), turn=-0.05, lean=0.2, crouch=1.8)
RISEN = dict(LOW, h=(-6.0, 13.6, -3.2), tip=(-0.5, 0.82, 0.28), edge=(-0.45, 0.15, 0.9), turn=-0.6, lean=0.06, crouch=0.8, stride=0.7, head=-0.15)

KEYS = [(0, m.REST, m.line), (3, LOW, m.out), (CUT-0.4, LOW, m.line), (CUT+0.3, m.held(DRAWN), m.line),
        (CUT+0.95, m.held(AHEAD), m.line), (STILL-0.2, m.held(RISEN), m.out), (SHEATHE, m.held(RISEN), m.line),
        (SHEATHE+1.4, m.held(m.TURN), m.smooth), (SHEATHE+2.6, m.MOUTH, m.smooth), (CLICK-0.7, m.LAST, m.out),
        (CLICK, m.SHUT, m.into), (HELD, m.SHUT, m.line), (END, m.REST, m.smooth)]

if __name__ == "__main__":
    m.generate("quantum_paths", KEYS)
