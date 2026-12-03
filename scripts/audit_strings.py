#!/usr/bin/env python3
"""Audit user-facing strings: generic "Muse" must not appear in strings.xml.

Strings whose key is listed in scripts/audit_allowlist.txt (official Muse app
pairing / attribution) are exempt. Exit code 0 = clean, 1 = violations.

Usage: python3 -I scripts/audit_strings.py
"""
import os
import re
import sys
import xml.etree.ElementTree as ET

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
STRINGS = os.path.join(ROOT, "app", "src", "main", "res", "values", "strings.xml")
ALLOWLIST = os.path.join(HERE, "audit_allowlist.txt")
PATTERN = re.compile(r"\bMuse\b")


def load_allowlist(path):
    keys = set()
    if not os.path.exists(path):
        return keys
    with open(path, encoding="utf-8") as f:
        for line in f:
            line = line.split("#", 1)[0].strip()
            if line:
                keys.add(line)
    return keys


def main():
    allowed = load_allowlist(ALLOWLIST)
    violations = []
    for el in ET.parse(STRINGS).getroot().iter("string"):
        name = el.get("name", "")
        text = "".join(el.itertext())
        if PATTERN.search(text) and name not in allowed:
            violations.append((name, text.strip().replace("\n", " ")))
    if violations:
        print(f"audit_strings: {len(violations)} violation(s) of generic 'Muse' in strings.xml:")
        for name, text in violations:
            print(f"  {name}: {text}")
        return 1
    print("audit_strings: OK (no generic 'Muse' outside the allowlist)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
