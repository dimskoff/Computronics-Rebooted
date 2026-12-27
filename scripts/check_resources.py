"""Verify game resources and the OC manual using only Python 3.11+."""
import json
import re
import sys
import tomllib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "src/main"
JAVA = MAIN / "java/pl/asie/computronics"
ASSETS = MAIN / "resources/assets/computronics"
DATA = MAIN / "resources/data/computronics"
errors = []


def check(condition, message):
    if not condition:
        errors.append(message)


def unique(pairs):
    result = {}
    for key, value in pairs:
        check(key not in result, f"Duplicate JSON key {key} in {current}")
        result[key] = value
    return result


documents = {}
for current in (MAIN / "resources").rglob("*.json"):
    documents[current] = json.loads(current.read_text(encoding="utf-8"), object_pairs_hook=unique)

blocks = set(re.findall(r'= machine\("(\w+)"', (JAVA / "init/ModBlocks.java").read_text(encoding="utf-8")))
items = blocks | set(re.findall(r'= (?:item|tape)\("(\w+)"', (JAVA / "init/ModItems.java").read_text(encoding="utf-8")))
check(bool(blocks) and len(items) > len(blocks), "registry parsing failed")
for name in sorted(items):
    recipe = documents.get(DATA / "recipe" / f"{name}.json", {})
    check(recipe.get("result", {}).get("id") == "computronics:" + name, f"Invalid recipe for {name}")
    check(ASSETS / "models/item" / f"{name}.json" in documents, f"No item model for {name}")
for name in sorted(blocks):
    check(ASSETS / "blockstates" / f"{name}.json" in documents, f"No blockstate for {name}")
    check(DATA / "loot_table/blocks" / f"{name}.json" in documents, f"No loot table for {name}")

for path, model in documents.items():
    if "models" in path.parts or "blockstates" in path.parts:
        for ref in re.findall(r'"(?:model|parent)": "computronics:([^"]+)"', json.dumps(model)):
            check(ASSETS / "models" / (ref + ".json") in documents, f"{path} missing model {ref}")
        for ref in model.get("textures", {}).values():
            if isinstance(ref, str) and ref.startswith("computronics:"):
                png = ASSETS / "textures" / (ref.split(":", 1)[1] + ".png")
                check(png.is_file(), f"{path} missing texture {ref}")
for event in documents[ASSETS / "sounds.json"].values():
    for sound in event["sounds"]:
        name = sound["name"] if isinstance(sound, dict) else sound
        if name.startswith("computronics:"):
            check((ASSETS / "sounds" / (name.split(":", 1)[1] + ".ogg")).is_file(), f"Missing audio {name}")

english = documents[ASSETS / "lang/en_us.json"]
java_text = "\n".join(f.read_text(encoding="utf-8") for f in JAVA.rglob("*.java"))
keys = set(re.findall(r'translatable\("([\w.]*\.computronics\.\w+[\w.]*)"', java_text))
for locale in ("en_us", "ru_ru"):
    labels = documents[ASSETS / "lang" / (locale + ".json")]
    check(labels.keys() == english.keys(), f"{locale} differs from en_us: {labels.keys() ^ english.keys()}")
    for key in keys:
        if not key.endswith("."):
            check(key in labels, f"{locale} missing {key}")
    for key, value in labels.items():
        check(value.count("%s") == english.get(key, "").count("%s"), f"{locale} placeholders for {key}")
    manual = ASSETS / "doc" / locale / "computronics"
    index = (manual / "index.md").read_text(encoding="utf-8")
    for item in sorted(items):
        group = "block" if item in blocks else "item"
        check(f"{group}.computronics.{item}" in labels, f"{locale} missing name for {item}")
        page = "tape" if group == "item" and item.startswith("tape_") else item
        link = f"{group}/{page}.md"
        check((manual / link).is_file() and f"({link})" in index, f"{locale} missing page or index link for {item}")
    for page in manual.rglob("*.md"):
        for ref in re.findall(r'\]\(([^)#]+)', page.read_text(encoding="utf-8")):
            if "://" not in ref:
                check((page.parent / ref).is_file(), f"{page} broken link {ref}")

for disk in (ASSETS / "loot").rglob("*.lua"):
    check(not disk.read_bytes().startswith(b"\xef\xbb\xbf"), f"{disk} has BOM incompatible with LuaJ")

for config, suffix in (("Server", "common"), ("Client", "client")):
    with (ROOT / f"default_configs/computronics-{suffix}.toml").open("rb") as stream:
        values = tomllib.load(stream)
    declared = (JAVA / f"config/Computronics{config}Config.java").read_text(encoding="utf-8")
    expected = {}
    for section in re.split(r'b\.push\("', declared)[1:]:
        name, source = section.split('"', 1)
        expected[name] = {key: json.loads(default) for key, default in re.findall(
            r'\.define(?:InRange)?\("(\w+)",\s*("[^"]*"|-?[0-9.]+|true|false)', source)}
    check(values == expected, f"{suffix} TOML keys or defaults differ from Java specification")

print(f"{len(documents)} JSON files, {len(items)} items including {len(blocks)} blocks, "
      f"{len(english)} translation keys, 2 manuals and 2 TOML files checked")
if errors:
    sys.exit("\n".join(errors))
