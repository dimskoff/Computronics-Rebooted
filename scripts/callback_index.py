"""Build a navigation index of Java OC callbacks, without executing the mod."""
import re
from pathlib import Path

root = Path(__file__).resolve().parents[1]
src = root / "src/main/java/pl/asie/computronics"
pattern = re.compile(
    r'@Callback\b(?:\s*\((?:[^"()]|"(?:\\.|[^"\\])*")*\))?\s*'
    r'(?:(?:public|final|override|synchronized|abstract|protected|private|static)\s+)*'
    r'Object\[\]\s+(\w+)\s*\('
)


def methods(path):
    code = path.read_text(encoding="utf-8-sig")
    for match in pattern.finditer(code):
        value = re.search(r'\bvalue\s*=\s*"([^"]+)"', match[0])
        name = value[1] if value else match[1]
        yield name, code.count("\n", 0, match.start()) + 1


def main():
    rows = []
    total = 0
    for path in sorted(src.rglob("*.java"), key=lambda p: p.as_posix()):
        found = list(methods(path))
        annotations = re.findall(r'^\s*@Callback\b', path.read_text(encoding="utf-8-sig"), re.M)
        if len(found) != len(annotations):
            raise SystemExit(f"Unmatched callback in {path} (found {len(found)} of {len(annotations)})")
        if not found:
            continue
        total += len(found)
        url = "../" + path.relative_to(root).as_posix()
        links = [f"[{name}]({url}#L{line})" for name, line in sorted(found)]
        rows.append(f"| {path.stem} | {', '.join(links)} |")
    text = [
        "# Declared OpenComputers callbacks", "",
        f"{total} annotations in {len(rows)} Java files. Each link points to a declaration.",
        "A getter can be a property. Inherited methods and runtime availability depend on the host and configuration.",
        "Run `python scripts/callback_index.py` to regenerate this file.", "",
        "| Implementation | Names |", "|---|---|", *rows
    ]
    (root / "docs/CALLBACKS.md").write_text("\n".join(text) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
