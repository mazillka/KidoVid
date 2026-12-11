#!/usr/bin/env python3
"""Fail when a translated strings.xml drifts from the default one (missing keys, bad placeholders, raw apostrophes)."""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "app/src/main/res"
PLACEHOLDER = re.compile(r"%(?:\d+\$)?[sdfx]")
RAW_APOSTROPHE = re.compile(r"(?<!\\)'")


def load(path: Path) -> dict:
    strings = {}
    for node in ET.parse(path).getroot().iter("string"):
        if node.get("translatable") == "false":
            continue
        strings[node.get("name")] = "".join(node.itertext())
    return strings


def main() -> int:
    default = load(RES / "values/strings.xml")
    problems = []
    for locale_file in sorted(RES.glob("values-*/strings.xml")):
        locale = locale_file.parent.name
        translated = load(locale_file)
        for key in sorted(default.keys() - translated.keys()):
            problems.append(f"{locale}: missing '{key}'")
        for key in sorted(translated.keys() - default.keys()):
            problems.append(f"{locale}: '{key}' is not in the default strings")
        for key in default.keys() & translated.keys():
            if sorted(PLACEHOLDER.findall(default[key])) != sorted(PLACEHOLDER.findall(translated[key])):
                problems.append(f"{locale}: '{key}' has different placeholders than the default")
        raw = locale_file.read_text(encoding="utf-8")
        for match in re.finditer(r'<string name="([^"]+)"[^>]*>([^<]*)<', raw):
            if RAW_APOSTROPHE.search(match.group(2)):
                problems.append(f"{locale}: '{match.group(1)}' has an unescaped apostrophe (use \\')")
    for problem in problems:
        print(f"LOCALIZATION: {problem}")
    print(f"{len(problems)} problem(s) found" if problems else f"{len(default)} strings are in sync")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
