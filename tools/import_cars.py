#!/usr/bin/env python3
"""Build catalogue/cars.json from the website's car data (thomasgorisse.github.io willitfit/data/cars).

The website and the apps share one car list: each car keeps its measured or estimated figures, the
"estimated" flag per figure and the source of each figure, so a source can be removed everywhere in
one step. Run: python3 tools/import_cars.py <path to thomasgorisse.github.io/willitfit/data/cars>
"""
import json, pathlib, sys

FIELDS = ("openingWidth", "openingHeight", "floorLengthSeatsUp", "floorWidth", "height", "floorLengthSeatsDown")

def main(src):
    cars = []
    for f in sorted(pathlib.Path(src).glob("*.json")):
        d = json.loads(f.read_text())
        dims = {}
        for k in FIELDS:
            v = d["cm"].get(k) or {}
            if v.get("value") is None:
                continue
            s = d["sources"][v["src"]]
            dims[k] = {"cm": v["value"], "estimated": bool(v.get("estimated")), "source": s["name"], "url": s["url"]}
        cars.append({"id": d["id"], "make": d["make"], "model": d["model"], "years": d.get("years", ""),
                     "body": d.get("body", ""), "markets": d.get("markets", []), "dims": dims})
    root = pathlib.Path(__file__).resolve().parent.parent
    text = json.dumps({"version": 1, "count": len(cars), "cars": cars}, ensure_ascii=False, separators=(",", ":")) + "\n"
    # Android reads catalogue/cars.json; the iOS Swift package bundles its own copy, kept identical.
    for out in (root / "catalogue" / "cars.json", root / "ios/WillItFitCore/Sources/WillItFitCore/Resources/cars.json"):
        out.write_text(text)
        print(f"{len(cars)} cars -> {out}")

if __name__ == "__main__":
    main(sys.argv[1])
