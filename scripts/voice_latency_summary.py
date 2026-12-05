#!/usr/bin/env python3
"""Summarise Asta's voice-latency CSV: p50/p95 per stage and per mode (task 5.6, spec voice-loop).

Fetch the file from the device first (it lives in app-private storage, not in the workspace):

    # rooted target (Pocophone F1, Magisk):
    adb exec-out su -c cat /data/data/ai.asta.gadget/files/asta-state/voice-latency.csv > voice-latency.csv
    # debuggable build without root:
    adb exec-out run-as ai.asta.gadget cat files/asta-state/voice-latency.csv > voice-latency.csv

Then:  python3 scripts/voice_latency_summary.py voice-latency.csv [more.csv ...]   ("-" = stdin)

The CSV holds numbers only (waktu_epoch,mode,T1-T0,T2-T1,T3-T2,T4-T3,T5-T4,T5-T0,sukses).
When T3 was not detected, T3-T2 and T4-T3 are empty; "T4-T2 (gab.)" below is then derived as
T5-T0 - (T1-T0) - (T2-T1) - (T5-T4) so the Muse-side part is still visible. Failed conversations
(sukses=0) count in the success rate but not in the latency percentiles.
"""
import csv
import math
import sys

STAGES = ["T1-T0", "T2-T1", "T3-T2", "T4-T3", "T5-T4", "T5-T0"]
COMBINED = "T4-T2 (gab.)"
HEADER = ["waktu_epoch", "mode"] + STAGES + ["sukses"]


def percentile(values, p):
    """Nearest-rank percentile of a non-empty list (p in 0..100)."""
    ordered = sorted(values)
    rank = max(1, math.ceil(p / 100 * len(ordered)))
    return ordered[rank - 1]


def _int(text):
    text = (text or "").strip()
    return int(text) if text.lstrip("-").isdigit() else None


def read_rows(lines):
    """Parse CSV lines into dicts; skips the header, blank and malformed lines."""
    rows = []
    for record in csv.reader(lines):
        if not record or record == HEADER or len(record) != len(HEADER):
            continue
        mode = record[1].strip()
        if mode not in ("cloud", "lokal") or record[-1].strip() not in ("0", "1"):
            continue
        row = {"mode": mode, "ok": record[-1].strip() == "1"}
        for name, value in zip(STAGES, record[2:-1]):
            row[name] = _int(value)
        parts = [row["T5-T0"], row["T1-T0"], row["T2-T1"], row["T5-T4"]]
        row[COMBINED] = (parts[0] - parts[1] - parts[2] - parts[3]) if None not in parts else None
        rows.append(row)
    return rows


def summarise(rows):
    """{mode: {"count", "ok", "stages": {stage: (n, p50, p95)}}} for successful rows."""
    result = {}
    for mode in ("cloud", "lokal"):
        mine = [r for r in rows if r["mode"] == mode]
        if not mine:
            continue
        good = [r for r in mine if r["ok"]]
        stages = {}
        for name in STAGES + [COMBINED]:
            values = [r[name] for r in good if r[name] is not None and r[name] >= 0]
            if values:
                stages[name] = (len(values), percentile(values, 50), percentile(values, 95))
        result[mode] = {"count": len(mine), "ok": len(good), "stages": stages}
    return result


def render(summary):
    if not summary:
        return "Tidak ada baris latensi yang valid."
    out = []
    for mode, data in summary.items():
        out.append(f"mode={mode}: {data['ok']}/{data['count']} sukses")
        out.append(f"  {'tahap':<14}{'n':>5}{'p50 ms':>10}{'p95 ms':>10}")
        for name in STAGES + [COMBINED]:
            if name in data["stages"]:
                n, p50, p95 = data["stages"][name]
                out.append(f"  {name:<14}{n:>5}{p50:>10}{p95:>10}")
    return "\n".join(out)


def main(argv):
    if len(argv) < 2:
        print(__doc__.strip(), file=sys.stderr)
        return 2
    lines = []
    for path in argv[1:]:
        if path == "-":
            lines.extend(sys.stdin.read().splitlines())
        else:
            with open(path, encoding="utf-8") as handle:
                lines.extend(handle.read().splitlines())
    print(render(summarise(read_rows(lines))))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
