#!/usr/bin/env python3
"""Convert Material Symbols SVGs (viewBox "0 -960 960 960") to Android VectorDrawables.

Usage: python3 -I scripts/svg_to_vd.py OUT_DIR SVG [SVG ...]

Each `<name>_24px.svg` (or `<name>.svg`) becomes OUT_DIR/ic_<name>.xml:
24dp x 24dp, viewport 960x960, paths wrapped in <group translateY=960> because the
source viewBox starts at y=-960. fillColor is @color/asta_text (views re-tint via tint).
Only plain <path d="..."> elements are supported; anything else aborts with an error.
"""
import os
import re
import sys
import xml.etree.ElementTree as ET

SVG_NS = "{http://www.w3.org/2000/svg}"
FILL = "@color/asta_text"


def convert(svg_path: str) -> str:
    root = ET.parse(svg_path).getroot()
    vb = root.get("viewBox", "").split()
    if vb != ["0", "-960", "960", "960"]:
        raise SystemExit(f"{svg_path}: unexpected viewBox {root.get('viewBox')!r}")
    paths = []
    for el in root.iter():
        tag = el.tag.replace(SVG_NS, "")
        if tag == "svg":
            continue
        if tag != "path":
            raise SystemExit(f"{svg_path}: unsupported element <{tag}>")
        d = el.get("d")
        if not d:
            raise SystemExit(f"{svg_path}: <path> without d")
        paths.append(re.sub(r"\s+", " ", d.strip()))
    if not paths:
        raise SystemExit(f"{svg_path}: no <path> found")
    body = "\n".join(
        f'        <path\n            android:fillColor="{FILL}"\n            android:pathData="{d}" />'
        for d in paths
    )
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="24dp"\n'
        '    android:height="24dp"\n'
        '    android:viewportWidth="960"\n'
        '    android:viewportHeight="960">\n'
        '    <group android:translateY="960">\n'
        f"{body}\n"
        "    </group>\n"
        "</vector>\n"
    )


def main(argv):
    if len(argv) < 3:
        print(__doc__)
        return 2
    out_dir = argv[1]
    os.makedirs(out_dir, exist_ok=True)
    for svg in argv[2:]:
        name = os.path.basename(svg)
        name = re.sub(r"(_24px)?\.svg$", "", name)
        out = os.path.join(out_dir, f"ic_{name}.xml")
        with open(out, "w", encoding="utf-8") as f:
            f.write(convert(svg))
        print(out)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
