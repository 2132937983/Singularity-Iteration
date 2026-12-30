#!/usr/bin/env python3
"""The suit pages of the in-game manual, in English, Chinese and Japanese (0.1.11.447).

Everything with a number comes from the source: the units from rule/Blueprint.java, their figures from rule/Figure.java, the
couplings from Coupling.java, the bays and costs from the classes that work with them, names and descriptions from the language
files. Only the prose is here (and in suit_manual_text.py). Run it after a change of any of them.

    python3 tools/suit_manual.py [root] [--check]
"""
import json, re, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
from suit_manual_text import NOTES, PAGES, WORDS, DUTY

ROOT = Path(next((a for a in sys.argv[1:] if not a.startswith("--")), ".")) if __name__ == "__main__" else Path(".")
CHECK = "--check" in sys.argv
JAVA = ROOT / "src/main/java/com/miophas/singularity_iteration/common/suit"
RES = ROOT / "src/main/resources/assets/mio_icif"
MANUAL = RES / "guides/mio_icif/manual"
LANGS = [("en_us", ""), ("zh_cn", "_zh_cn/"), ("ja_jp", "_ja_jp/")]
LINEAGE = {"ballistic": "smart_guidance", "blast_warning": "threat_sensor", "thermal_camo": "optical_camo", "jammer": "emp_emitter",
           "gecko_setae": "shock_gel", "heat_sink_fins": "thermoregulator", "hydrophobic": "toxin_filter",
           "kinetic_generator": "micro_capacitor", "solar_skin": "micro_capacitor"}
NO_MK2_OLD = {"blast_warning"}


def java(name): return (JAVA / name).read_text(encoding="utf-8")


def need(pattern, text, what):
    m = re.search(pattern, text)
    if not m: raise SystemExit(f"suit_manual: {what} not found in the source")
    return m


def number(name, file):
    """A constant or the default of a config value."""
    text = java(file)
    m = re.search(rf'\b{name} = ([0-9_.]+)', text) or re.search(rf'"{name}", ([0-9_.]+)', text)
    if not m: raise SystemExit(f"suit_manual: {name} not found in {file}")
    return float(m.group(1).replace("_", ""))


UNITS = []
for m in re.finditer(r'^    [A-Z_]+\("([a-z_]+)", 0x[0-9A-F]+, "([HCLF]+)", "([NQ]+)", (\d+), ([A-Z]+), (\d+), Duty\.([A-Z]+), ([^,]+),', java("rule/Blueprint.java"), re.M):
    id, slots, suits, size, discipline, drain, duty, traits = m.groups()
    UNITS.append(dict(id=id, slots=slots, suits=suits, size=int(size), discipline=discipline.lower(), drain=int(drain), duty=duty,
                      mk2="Trait.MK2" in traits, structural="STRUCTURAL" in traits, visor="VISOR" in traits))
if len(UNITS) != 24: raise SystemExit(f"suit_manual: {len(UNITS)} units read from Blueprint.java")
FIGURES = {}
for m in re.finditer(r'^    ([A-Z_]+)\(Blueprint\.([A-Z_]+), Unit\.([A-Z_0-9]+), ([0-9_., ]+?)(, true)?\)[,;]', java("rule/Figure.java"), re.M):
    FIGURES.setdefault(m.group(2).lower(), []).append((m.group(1).lower(), m.group(3).lower(), [float(v.replace("_", "")) for v in m.group(4).split(",")]))
BURST = {}
for m in re.finditer(r'^    ([A-Z_]+)\(unit\(\)(.*?)\n    (?=[A-Z_]+\(unit|/\*\*|\w)', java("SuitModuleType.java") + "\n    x", re.M | re.S):
    b = re.search(r'\.burst\("\w+", \d+, (?:single\((\d+), (\d+), (\d+)\)|new SuitBurstSpec\((\d+), (\d+), (\d+))', m.group(2))
    if b: BURST[m.group(1).lower()] = [int(v) for v in (b.groups()[:3] if b.group(1) else b.groups()[3:])]
if len(BURST) != 5: raise SystemExit(f"suit_manual: {sorted(BURST)} are the bursts read from SuitModuleType.java")
COUPLINGS = [(m.group(1), m.group(2).lower(), m.group(3).lower()) for m in
             re.finditer(r'\("([a-z_]+)", Signal\.\w+, SuitModuleType\.(\w+), SuitModuleType\.(\w+)\)', java("Coupling.java"))]
if len(COUPLINGS) != 13: raise SystemExit(f"suit_manual: {len(COUPLINGS)} couplings read from Coupling.java")


def plain(v):
    v = round(v * 100) / 100
    return (f"{int(v):,}" if v >= 1000 else str(int(v))) if v == int(v) else f"{v:.2f}".rstrip("0")


class Page:
    def __init__(self, lang, index):
        self.t = json.loads((RES / f"lang/{lang}.json").read_text(encoding="utf-8"))
        self.i = index
        self.w = {k: v[index] for k, v in WORDS.items()}

    def name(self, unit): return self.t[f"module.mio_icif.{unit}"]

    def slots(self, slots):
        return " / ".join(self.t["module.mio_icif.slot." + {"H": "head", "C": "chest", "L": "legs", "F": "feet"}[s]] for s in slots)

    def value(self, v, unit):
        text = plain(v * 100 if unit.startswith("percent") else v)
        return self.t[f"figure.mio_icif.unit.{unit}"].replace("%%", "\0").replace("%s", text).replace("\0", "%")

    def link(self, item): return f'<ItemLink id="mio_icif:module/{item}" />'

    def unit(self, u):
        id, w, own = u["id"], self.w, "item_module_" + u["id"]
        olds = [o for o, n in LINEAGE.items() if n == id]
        items = [own] + ([own + "_mk2"] if u["mk2"] else [])
        for o in olds: items += [f"item_module_{o}"] + ([] if o in NO_MK2_OLD else [f"item_module_{o}_mk2"])
        out = ["---", "navigation:", f'  title: "{self.name(id)}"', f"  icon: mio_icif:module/{own}", "  parent: suit/index.md",
               f"  position: {20 + UNITS.index(u)}", "item_ids:"] + [f"  - mio_icif:module/{i}" for i in items] + ["---", "",
               f"# {self.name(id)}", "", f'<ItemImage id="mio_icif:module/{own}" scale="3" />', "", f"## {w['function']}", ""]
        out += split(self.t[f"module.mio_icif.{id}.desc"], self.i)
        suit = w["both"] if u["suits"] == "NQ" else w["nano"] if u["suits"] == "N" else w["quantum"]
        bay = ("1" if u["size"] == 1 else w["bay_shared"].format(u["size"])) if u["suits"] == "NQ" else w["bay_nano"].format(u["size"]) if u["suits"] == "N" else w["bay_quantum"]
        rows = [(w["fits"], self.slots(u["slots"])), (w["suit"], suit), (w["bay"], bay),
                (w["discipline"], self.t[f"suit.mio_icif.discipline.{u['discipline']}"]),
                (w["power"], w["no_drain"] if u["drain"] == 0 else f"{u['drain']} EU/t")]
        if u["structural"]: rows.append((w["works"], w["structural"]))
        else: rows.append((w["works"], DUTY[u["duty"]][self.i]))
        if u["visor"]: rows.append((w["display"], w["visor"]))
        out += ["", f"## {w['data']}", "", f"| {w['item']} | {w['val']} |", "|---|---|"] + [f"| {a} | {b} |" for a, b in rows]
        if id in FIGURES:
            top = 3 if u["mk2"] else 2
            heads = [w["mk1"], w["mk2"], w["resonant"]] if u["mk2"] else [w["mk1"], w["resonant"]]
            out += ["", f"| {w['figure']} | " + " | ".join(heads) + " |", "|---" * (top + 1) + "|"]
            for key, unit, values in FIGURES[id]:
                cells = values[:top]
                if key == "storage": cells = [values[0], values[1], values[1]]
                out.append(f"| {self.t['figure.mio_icif.' + key]} | " + " | ".join("-" if v == 0 else self.value(v, unit) for v in cells) + " |")
        if id in BURST:
            _, heat, cool = BURST[id]
            out += ["", w["burst_line"].format(name=self.t[f"module.mio_icif.{id}.action"], heat=heat, cool=plain(cool / 20))]
        pairs = [c for c in COUPLINGS if id in c[1:]]
        if pairs:
            out += ["", f"## {w['couplings']}", ""]
            for c, a, b in pairs:
                out.append(f"- **{self.t['suit.mio_icif.coupling.' + c]}** {w['open']}{self.name(b if a == id else a)}{w['close']}{w['colon']}{self.t['suit.mio_icif.coupling.' + c + '.desc']}")
        for head, lines in NOTES.get(id, []):
            out += ["", f"## {WORDS[head][self.i]}", ""] + [line[self.i] for line in lines]
        if olds:
            out += ["", f"## {w['before']}", "", w["before_line"].format(", ".join(self.link(f"item_module_{o}") for o in olds)), w["before_same"]]
        out += ["", f"## {w['recipe']}", "", f'<RecipesFor id="mio_icif:module/{own}" fallbackText="-" />']
        if u["mk2"]: out += ["", f'<RecipesFor id="mio_icif:module/{own}_mk2" fallbackText="-" />']
        return "\n".join(out) + "\n"

    # ------------------------------------------------------------ tables for the pages in suit_manual_text.py

    def table_units(self):
        w = self.w
        out = [f"| {w['unit']} | {w['fits']} | {w['bay_n']} | {w['bay_q']} | {w['discipline']} | {w['power']} |", "|---|---|---|---|---|---|"]
        for u in UNITS:
            nano = u["size"] if "N" in u["suits"] else "-"
            quantum = 1 if "Q" in u["suits"] else f"{u['size']}*"
            out.append(f"| {self.link('item_module_' + u['id'])} | {self.slots(u['slots'])} | {nano} | {quantum} | "
                       f"{self.t['suit.mio_icif.discipline.' + u['discipline']]} | {'-' if u['drain'] == 0 else str(u['drain']) + ' EU/t'} |")
        return "\n".join(out)

    def table_old(self):
        w = self.w
        return "\n".join([f"| {w['old']} | {w['now']} |", "|---|---|"] + [f"| {self.link('item_module_' + o)} | {self.link('item_module_' + n)} |" for o, n in LINEAGE.items()])

    def table_schemes(self):
        w, out = self.w, []
        out = [f"| {w['scheme']} | {w['for']} | {self.t['gui.mio_icif.suit_page.focus']} | {self.t['gui.mio_icif.suit_page.second']} |", "|---|---|---|---|"]
        for m in re.finditer(r'^    [A-Z]+\("([a-z]+)", 0x[0-9A-F]+, Discipline\.(\w+), Discipline\.(\w+)\)', java("rule/Scheme.java"), re.M):
            s, a, b = m.groups()
            out.append(f"| {self.t['suit.mio_icif.scheme.' + s]} | {self.t['suit.mio_icif.scheme.' + s + '.desc']} | "
                       f"{self.t['suit.mio_icif.discipline.' + a.lower()]} | {self.t['suit.mio_icif.discipline.' + b.lower()]} |")
        return "\n".join(out)

    def table_disciplines(self):
        w = self.w
        out = [f"| {w['discipline']} | {w['units']} |", "|---|---|"]
        for d in ("vector", "bastion", "insight", "veil", "link", "works"):
            out.append(f"| {self.t['suit.mio_icif.discipline.' + d]} | " + w["comma"].join(self.name(u["id"]) for u in UNITS if u["discipline"] == d) + " |")
        return "\n".join(out)

    def table_reflexes(self):
        w = self.w
        out = [f"| {w['reflex']} | {w['does']} | {w['default']} |", "|---|---|---|"]
        for m in re.finditer(r'^    [A-Z]+\("([a-z]+)", (true|false)\)', java("rule/Reflex.java"), re.M):
            out.append(f"| {self.t['suit.mio_icif.reflex.' + m.group(1)]} | {self.t['suit.mio_icif.reflex.' + m.group(1) + '.desc']} | {w['on'] if m.group(2) == 'true' else w['off']} |")
        return "\n".join(out)

    def table_couplings(self):
        w = self.w
        out = [f"| {w['coupling']} | {w['units']} | {w['does']} |", "|---|---|---|"]
        for c, a, b in COUPLINGS:
            out.append(f"| {self.t['suit.mio_icif.coupling.' + c]} | {self.link('item_module_' + a)} → {self.link('item_module_' + b)} | {self.t['suit.mio_icif.coupling.' + c + '.desc']} |")
        return "\n".join(out)

    def table_bursts(self):
        w, eu = self.w, number("euPerReservePoint", "nano/NanoConfig.java")
        out = [f"| {w['action']} | {w['unit']} | {w['heat']} | EU | {w['cooldown']} |", "|---|---|---|---|---|"]
        for id, (points, heat, cool) in BURST.items():
            camo = id == "optical_camo"
            out.append(f"| {self.t['module.mio_icif.' + id + '.action']} | {self.link('item_module_' + id)} | "
                       + (w["camo_heat"].format(heat, plain(FIGURES[id][0][2][0])) if camo else str(heat)) + f" | {plain(points * eu)} | {plain(cool / 20)}{w['s']} |")
        return "\n".join(out)

    def table_actions(self):
        w, q = self.w, "quantum/QuantumConfig.java"
        n = lambda k: number(k, q)
        rows = [("blink", "phase_jump_drive", plain(n("blinkCost")), w["per_charge"].format(plain(n("blinkCooldownTicks") / 20))),
                ("phase_shift", "phase_modulator", plain(n("phaseShiftCost")), plain(n("phaseShiftCooldownTicks") / 20) + w["s"]),
                ("force_field", "deflector_mk2", w["then"].format(plain(n("forceFieldStartCost")), plain(n("forceFieldPerSecond"))), plain(n("forceFieldCooldownTicks") / 20) + w["s"]),
                ("time_dilation", "behavior_predictor_mk2", plain(n("timeDilationCost")), plain(n("timeDilationCooldownTicks") / 20) + w["s"]),
                ("volley", "entanglement_relay", plain(n("volleyCost")), plain(n("volleyCooldownTicks") / 20) + w["s"])]
        out = [f"| {w['action']} | {w['unit']} | {w['coherence']} | {w['cooldown']} |", "|---|---|---|---|"]
        for a, u, c, cd in rows: out.append(f"| {self.t['quantum.mio_icif.action.' + a]} | {self.link('item_module_' + u)} | {c} | {cd} |")
        return "\n".join(out)

    def fill(self, text):
        t = lambda m: getattr(self, "table_" + m.group(1))()
        text = re.sub(r"\{\{(\w+)\}\}", t, text)
        return re.sub(r"\{=(\w+)@([A-Za-z]+(?:/[A-Za-z]+)?)(?:/(\d+))?\}", lambda m: plain(number(m.group(1), m.group(2) + ".java") / float(m.group(3) or 1)), text)


def split(text, index):
    parts = re.split(r"(?<=[.])\s+(?=[A-Z0-9])" if index == 0 else r"(?<=。)", text)
    return [p.strip() for p in parts if p.strip()]


stale = []


def write(path, text):
    if path.exists() and path.read_text(encoding="utf-8") == text: return
    stale.append(path)
    if not CHECK:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")


def main():
    for index, (lang, folder) in enumerate(LANGS):
        page = Page(lang, index)
        base = MANUAL / folder / "suit"
        for u in UNITS: write(base / "units" / (u["id"] + ".md"), page.fill(page.unit(u)))
        for old in LINEAGE:
            gone = base / "units" / (old + ".md")
            if gone.exists():
                stale.append(gone)
                if not CHECK: gone.unlink()
        for name, texts in PAGES.items(): write(base / (name + ".md"), page.fill(texts[index]).strip() + "\n")
    print(f"suit_manual: {len(stale)} pages {'out of date' if CHECK else 'written'}")
    sys.exit(1 if CHECK and stale else 0)


if __name__ == "__main__":
    main()
