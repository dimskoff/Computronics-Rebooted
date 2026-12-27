"""Validate the actual mod artifact after ./gradlew build (Python 3.11+)."""
import hashlib
import os
from pathlib import Path
import tomllib
import zipfile

root = Path(__file__).resolve().parents[1]
properties = dict(line.split("=", 1) for line in (root / "gradle.properties").read_text(
    encoding="utf-8").splitlines() if "=" in line and not line.startswith("#"))
version = properties["mod_version"]
tag = os.environ.get("GITHUB_REF", "")
if tag.startswith("refs/tags/v") and tag != "refs/tags/v" + version:
    raise SystemExit(f"Git tag {tag} differs from mod version {version}")
jar = root / "build/libs" / f"computronics-{version}.jar"
with zipfile.ZipFile(jar) as archive:
    bad = archive.testzip()
    if bad:
        raise SystemExit(f"Bad ZIP entry: {bad}")
    names = set(archive.namelist())
    if len(names) != len(archive.namelist()):
        raise SystemExit("Duplicate ZIP entries")
    config = tomllib.loads(archive.read("META-INF/neoforge.mods.toml").decode())
    mod, = config["mods"]
    if mod["modId"] != "computronics" or mod["version"] != version:
        raise SystemExit("Wrong mod ID or version")
    required = {"pl/asie/computronics/Computronics.class", "logo.png", "META-INF/accesstransformer.cfg"}
    resources = root / "src/main/resources"
    fixture = "data/computronics/structure/empty.nbt"
    required.update(p.relative_to(resources).as_posix() for p in resources.rglob("*") if p.is_file())
    required.discard(fixture)
    if required - names:
        raise SystemExit(f"Missing files: {sorted(required - names)}")
    for entry in names:
        if entry.startswith(("li/cil/", "local/computronics/qa/")) or "GameTests" in entry or entry == fixture:
            raise SystemExit(f"Unexpected dependency or test fixture: {entry}")
print(f"{hashlib.sha256(jar.read_bytes()).hexdigest()}  {jar.name}")
