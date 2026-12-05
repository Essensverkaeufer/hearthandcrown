"""CI check for client assets the GameTest server can't see (#74).

- every "hearthandcrown:..." texture/model referenced by a model or blockstate exists;
- every block with a blockstate and every registered item name we can find has an item model.
Exit 1 with a list of problems.
"""
import json
import os
import re
import sys

ROOT = "src/main/resources/assets/hearthandcrown"
JAVA = "src/main/java"
problems = []


def exists(kind, ref):
    ns, _, path = ref.partition(":")
    if not path:
        ns, path = "minecraft", ns
    if ns != "hearthandcrown":
        return True  # vanilla / other mods: not ours to check
    if kind == "texture":
        return os.path.isfile(f"{ROOT}/textures/{path}.png")
    return os.path.isfile(f"{ROOT}/models/{path}.json")


def walk_json(folder):
    for dirpath, _, files in os.walk(folder):
        for f in files:
            if f.endswith(".json"):
                p = os.path.join(dirpath, f)
                with open(p, encoding="utf-8") as fh:
                    yield p, json.load(fh)


for path, model in walk_json(f"{ROOT}/models"):
    parent = model.get("parent")
    if parent and not parent.startswith("builtin/") and not exists("model", parent):
        problems.append(f"{path}: parent {parent} missing")
    for key, tex in (model.get("textures") or {}).items():
        if not tex.startswith("#") and not exists("texture", tex):
            problems.append(f"{path}: texture {key}={tex} missing")

for path, state in walk_json(f"{ROOT}/blockstates"):
    refs = re.findall(r'"model"\s*:\s*"([^"]+)"', json.dumps(state))
    for ref in refs:
        if not exists("model", ref):
            problems.append(f"{path}: model {ref} missing")
    name = os.path.splitext(os.path.basename(path))[0]
    if not os.path.isfile(f"{ROOT}/models/item/{name}.json"):
        problems.append(f"block {name}: no item model")

# items registered with a literal id in Java (register("x"... / registerSimpleItem("x"... / registerItem(registry, "x"...)
items = set()
for dirpath, _, files in os.walk(JAVA):
    for f in files:
        if f.endswith(".java") and "GameTests" not in f:
            src = open(os.path.join(dirpath, f), encoding="utf-8").read()
            items.update(re.findall(r'ITEMS\.register\w*\(\s*"([a-z0-9_]+)"', src))
            items.update(re.findall(r'registerItem\(\s*registry\s*,\s*"([a-z0-9_]+)"', src))
for item in sorted(items):
    if not os.path.isfile(f"{ROOT}/models/item/{item}.json"):
        problems.append(f"item {item}: no item model")

if problems:
    print("Asset problems (these render purple-black in game):")
    print("\n".join("  " + p for p in problems))
    sys.exit(1)
print(f"OK: asset references resolve ({len(items)} registered items checked).")
