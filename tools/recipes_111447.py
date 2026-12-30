#!/usr/bin/env python3
"""0.1.11.447: recipes, unlocks and the item tag of the suit units after nine of them went into others.

A unit that took over another one is made from the telling parts of both; the old recipes are gone; an old item is
changed one for one into the item of its new unit. The unlock files follow RecipeUnlockProvider, so `runData` writes the same.

    python3 tools/recipes_111447.py [root] [--check]
"""
import hashlib, json, re, sys
from collections import Counter
from pathlib import Path

ROOT = Path(next((a for a in sys.argv[1:] if not a.startswith("--")), "."))
CHECK = "--check" in sys.argv
RES, GEN = ROOT / "src/main/resources/data", ROOT / "src/generated/resources"
SUIT = RES / "mio_icif/recipe/suit"
LINEAGE = {"ballistic": "smart_guidance", "blast_warning": "threat_sensor", "thermal_camo": "optical_camo", "jammer": "emp_emitter",
           "gecko_setae": "shock_gel", "heat_sink_fins": "thermoregulator", "hydrophobic": "toxin_filter",
           "kinetic_generator": "micro_capacitor", "solar_skin": "micro_capacitor"}
OLD_WITHOUT_MK2 = {"blast_warning"}
CARBON, IRIDIUM, ADVANCED, ELITE = "#c:plates/carbon", "#c:plates/iridium", "#c:circuits/advanced", "#c:circuits/elite"
CRYSTAL = "~"  # the energy item that the recipe already has under E

SHAPES = {
    "smart_guidance": (["PSP", "CXC", "BTB"], dict(P=CARBON, S="minecraft:spyglass", C=ELITE, X="minecraft:crossbow", B=IRIDIUM, T="minecraft:target")),
    "threat_sensor": (["PEP", "CXC", "NBN"], dict(P=CARBON, E="minecraft:ender_eye", C=ADVANCED, X="minecraft:calibrated_sculk_sensor", N="minecraft:tnt", B=IRIDIUM)),
    "optical_camo": (["FGF", "CMC", "PIP"], dict(F="minecraft:phantom_membrane", G="minecraft:tinted_glass", C=ADVANCED, M=IRIDIUM, P=CARBON, I="minecraft:blue_ice")),
    "emp_emitter": (["ARA", "CMC", "PEP"], dict(A="minecraft:amethyst_shard", R="minecraft:lightning_rod", C=ADVANCED, M=IRIDIUM, P=CARBON, E=CRYSTAL)),
    "shock_gel": (["PBP", "GCG", "SES"], dict(P=CARBON, B="minecraft:slime_block", G="minecraft:slime_ball", C=ADVANCED, S="minecraft:string", E="minecraft:spider_eye")),
    "thermoregulator": (["VHV", "HMH", "PCP"], dict(V="mio_icif:reactor/item_reactor_vent", H="mio_icif:resource/item_heatconductor", M="#c:plates/alloy", P=CARBON, C=ADVANCED)),
    "toxin_filter": (["PKP", "HCH", "SKS"], dict(P=CARBON, K="minecraft:charcoal", H="minecraft:honeycomb", C=ADVANCED, S="minecraft:prismarine_shard")),
    "micro_capacitor": (["DRD", "ECE", "PIP"], dict(D="minecraft:daylight_detector", R="minecraft:redstone_block", E=CRYSTAL, C=ADVANCED, P=CARBON, I="minecraft:piston")),
}
stale = []


def write(path, text):
    if path.exists() and path.read_text(encoding="utf-8") == text: return
    stale.append(str(path.relative_to(ROOT)))
    if not CHECK:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")


def drop(path):
    if not path.exists(): return
    stale.append("- " + str(path.relative_to(ROOT)))
    if not CHECK: path.unlink()


def item(id, tier): return f"mio_icif:module/item_module_{id}" + ("_mk2" if tier == 2 else "")


def recipes():
    for unit, (pattern, key) in SHAPES.items():
        path = SUIT / f"item_module_{unit}.json"
        now = json.loads(path.read_text(encoding="utf-8"))
        out = {}
        for sign, what in key.items():
            out[sign] = now["key"]["E"] if what == CRYSTAL else {"tag": what[1:]} if what[0] == "#" else {"item": what}
        now["pattern"], now["key"] = pattern, out
        write(path, json.dumps(now, indent=2, ensure_ascii=False) + "\n")
    for old, new in LINEAGE.items():
        for tier in (1, 2):
            drop(SUIT / f"item_module_{old}{'_mk2' if tier == 2 else ''}.json")
            if tier == 2 and old in OLD_WITHOUT_MK2: continue
            write(SUIT / f"from_{old}{'_mk2' if tier == 2 else ''}.json", json.dumps({
                "type": "minecraft:crafting_shapeless", "category": "equipment", "ingredients": [{"item": item(old, tier)}],
                "result": {"id": item(new, tier), "count": 1}}, indent=2) + "\n")


# ---------------------------------------------------------------- the unlocks, as RecipeUnlockProvider makes them

BOOK = {"minecraft:" + t for t in ("crafting_shaped", "crafting_shapeless", "smelting", "blasting", "smoking", "campfire_cooking",
        "stonecutting", "smithing_transform")} | {"mio_icif:charge_carrying", "mio_icif:charge_carrying_shapeless"}


def collect(e, keys):
    if isinstance(e, list):
        for x in e: collect(x, keys)
    elif "tag" in e: keys.add("#" + e["tag"])
    elif "item" in e: keys.add(e["item"])
    elif isinstance(e.get("items"), str): keys.add(e["items"])
    elif "fluid" in e:
        if e["fluid"] == "minecraft:empty": keys.add("mio_icif:cell/item_cell_empty")
    else: raise SystemExit(f"unknown ingredient form {e}")


def unlocks():
    base, found, tags = RES / "mio_icif/recipe", {}, {}
    for f in sorted(base.rglob("*.json")):
        r = json.loads(f.read_text(encoding="utf-8"))
        if r["type"] in BOOK: found[str(f.relative_to(base))[:-5]] = r
    keys, uses = {}, Counter()
    for path, r in found.items():
        k = set()
        for e in r.get("key", {}).values(): collect(e, k)
        for field in ("ingredients", "ingredient", "base", "addition", "template"):
            if field in r: collect(r[field], k)
        keys[path] = k
        uses.update(k)

    def modded(tag):
        if tag in tags: return tags[tag]
        tags[tag] = False
        ns, name = tag.split(":")
        f = RES / ns / "tags/item" / (name + ".json")
        if f.exists():
            for e in json.loads(f.read_text(encoding="utf-8"))["values"]:
                v = e["id"] if isinstance(e, dict) else e
                if modded(v[1:]) if v[0] == "#" else v.startswith("mio_icif:"): tags[tag] = True
        return tags[tag]

    files = {}
    for path, r in found.items():
        own = [k for k in keys[path] if k.startswith("mio_icif:") or k[0] == "#" and modded(k[1:])]
        trigger = min(own or keys[path], key=lambda k: (uses[k], k))
        id = "mio_icif:" + path
        out = {"neoforge:conditions": r["neoforge:conditions"]} if "neoforge:conditions" in r else {}
        out |= {"parent": "minecraft:recipes/root",
                "criteria": {"has_ingredient": {"conditions": {"items": [{"items": trigger}]}, "trigger": "minecraft:inventory_changed"},
                             "has_the_recipe": {"conditions": {"recipe": id}, "trigger": "minecraft:recipe_unlocked"}},
                "requirements": [["has_the_recipe", "has_ingredient"]], "rewards": {"recipes": [id]}}
        files[f"data/mio_icif/advancement/recipes/{path}.json"] = json.dumps(out, indent=2, ensure_ascii=False)
    folder = GEN / "data/mio_icif/advancement/recipes"
    for f in folder.rglob("*.json"):
        if str(f.relative_to(GEN)) not in files: drop(f)
    for name, text in files.items():
        f = GEN / name
        if f.exists() and json.loads(f.read_text(encoding="utf-8")) == json.loads(text): continue
        write(f, text)
    # the list of the data generator: a later run then sees what is there
    for cache in (GEN / ".cache").iterdir():
        head = cache.read_text(encoding="utf-8").splitlines()[0]
        if head.endswith("SI recipe book unlocks"):
            lines = [hashlib.sha1((GEN / n).read_bytes() if (GEN / n).exists() else t.encode()).hexdigest() + " " + n for n, t in sorted(files.items())]
            write(cache, "\n".join([head] + lines))


def tag():
    path = RES / "mio_icif/tags/item/suit_modules.json"
    source = (ROOT / "src/main/java/com/miophas/singularity_iteration/common/suit/rule/Blueprint.java").read_text(encoding="utf-8")
    values = []
    for id, rest in re.findall(r'^    [A-Z_]+\("([a-z_]+)"(.*)$', source, re.M):
        values += [item(id, 1)] + ([item(id, 2)] if "Trait.MK2" in rest else [])
    for old in LINEAGE: values += [item(old, 1)] + ([] if old in OLD_WITHOUT_MK2 else [item(old, 2)])
    write(path, json.dumps({"values": sorted(values)}, indent=2) + "\n")


recipes()
if not CHECK or not stale: unlocks()
tag()
print(f"{len(stale)} files {'to change' if CHECK else 'changed'}")
for s in stale[:80]: print(" ", s)
sys.exit(1 if CHECK and stale else 0)
