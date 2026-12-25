# SPDX-License-Identifier: Apache-2.0
"""Prints the findings of a preview run, sorted by kind.

    python tools/nexus/audit.py build/ui-preview/<out> [--kind contrast] [--full] [--fail]

The kinds: failure (the screen did not draw), offscreen, cut (text with an ellipsis), raw key, number (five digits without a
comma), leaves window, overlap, on slot, contrast, keyboard (a control that the arrow keys do not reach). --fail makes the exit code 1 when there is a finding other than "cut".
"""
import argparse
import collections
import json
import pathlib
import sys

if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("run", type=pathlib.Path)
    p.add_argument("--kind")
    p.add_argument("--full", action="store_true")
    p.add_argument("--fail", action="store_true")
    a = p.parse_args()
    kinds = collections.defaultdict(dict)
    shots = json.loads((a.run / "report.json").read_text(encoding="utf-8"))
    for s in shots:
        if "failure" in s:
            kinds["failure"][(s["scene"], s["failure"][:120])] = {s["language"]}
        for f in s.get("findings", []):
            # one line for a finding that is there in each language and size
            detail = f["detail"].split(" @")[0] if f["kind"] == "contrast" else f["detail"][:70]
            kinds[f["kind"]].setdefault((s["scene"], f["text"][:60], detail), set()).add(f"{s['language'][:2]}/{s['size']}")
    for kind in sorted(kinds):
        if a.kind and kind != a.kind:
            continue
        rows = kinds[kind]
        print(f"## {kind}: {len(rows)}")
        for k, where in list(rows.items())[: None if a.full or a.kind else 25]:
            print("  ", " | ".join(k), "|", " ".join(sorted(where)))
        if not (a.full or a.kind) and len(rows) > 25:
            print("   ... --kind", kind)
    print(len(shots), "pictures")
    sys.exit(1 if a.fail and any(k != "cut" for k in kinds) else 0)
