#!/usr/bin/env python3
"""What the lab needs from classes that need Minecraft, read from their source: one fact per line, tab-separated."""
import json, re, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import suit_manual as m

N, Q, L = "nano/NanoConfig.java", "quantum/QuantumConfig.java", "SuitModules.java"
out = []
say = lambda *a: out.append("\t".join(str(x) for x in a))
for unit, (points, heat, cool) in m.BURST.items(): say("burst", unit, points, heat, cool)
for id, unit, level in re.findall(r'\("([a-z_]+)", SuitModuleType\.(\w+), (\d)\)', m.java("quantum/QuantumActions.java")):
    key = {"blink": "blink", "phase_shift": "phaseShift", "force_field": "forceField", "time_dilation": "timeDilation", "volley": "volley"}[id]
    cost = m.number(key + ("StartCost" if id == "force_field" else "Cost"), Q)
    say("action", id, unit.lower(), level, cost, m.number(key + "CooldownTicks", Q), m.number("forceFieldPerSecond", Q) if id == "force_field" else 0)
for c, a, b in m.COUPLINGS: say("coupling", c, a, b)
for key, file in (("heatDissipationPerSecond", N), ("overheatResumeBelow", N), ("euPerReservePoint", N), ("regenDelayTicks", Q),
                  ("coherenceRegenPerSecond", Q), ("euPerCoherencePoint", Q), ("decoherenceTicks", Q), ("LIVING_LINING_LP", L), ("LATTICE_STEP", L)):
    say("number", key, m.number(key, file))
def by_slot(method):
    body = m.need(rf"static int {method}\(EquipmentSlot slot\) \{{(.*?)\n    \}}", re.sub(r"\r", "", m.java(L)).replace("\n", "\x01").replace("\x01    }", "\n    }"), method).group(1)
    found = {}
    for names, value in re.findall(r"case ([A-Z, ]+) -> (\d+);", body):
        for n in names.split(", "): found[n] = value
    return [found.get(s, re.search(r"default -> (\d+)", body).group(1)) for s in ("HEAD", "CHEST", "LEGS", "FEET")]
say("bay", "nano", *by_slot("latticeBase"))
say("bay", "quantum", *by_slot("capacity"))
t = json.loads((m.RES / "lang/zh_cn.json").read_text(encoding="utf-8"))
for u in m.UNITS: say("name", u["id"], t["module.mio_icif." + u["id"]])
for u in m.BURST: say("name", "burst." + u, t[f"module.mio_icif.{u}.action"])
for k in ("vector", "bastion", "insight", "veil", "link", "works"): say("name", "discipline." + k, t["suit.mio_icif.discipline." + k])
for k in ("combat", "mobility", "works", "stealth"): say("name", "scheme." + k, t["suit.mio_icif.scheme." + k])
for c, _, _ in m.COUPLINGS: say("name", "coupling." + c, t["suit.mio_icif.coupling." + c]); say("name", "does." + c, t[f"suit.mio_icif.coupling.{c}.desc"])
for a in ("blink", "phase_shift", "force_field", "time_dilation", "volley"): say("name", "action." + a, t["quantum.mio_icif.action." + a])
for id, rows in m.FIGURES.items():
    for key, unit, _ in rows: say("name", "figure." + key, t["figure.mio_icif." + key]); say("name", "unit." + unit, t["figure.mio_icif.unit." + unit])
print("\n".join(dict.fromkeys(out)))
