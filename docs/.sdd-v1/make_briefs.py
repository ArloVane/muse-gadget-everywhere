"""Extract per-task briefs ("### Tugas N") from the plan, prefixed by Global Constraints."""
import pathlib, re, sys

plan = pathlib.Path(sys.argv[1]).read_text()
out = pathlib.Path(sys.argv[2])
gc = re.search(r"## Global Constraints\n(.*?)\n---", plan, re.S).group(1)
rf = re.search(r"## Review Focus\n(.*?)\n---", plan, re.S).group(1)
fm = re.search(r"## Peta berkas\n(.*?)\n---", plan, re.S).group(1)
parts = re.split(r"(?m)^### Tugas (\d+):", plan)
for i in range(1, len(parts), 2):
    n = parts[i]
    body = parts[i + 1].split("\n---")[0].split("\n## ")[0]
    text = (f"# Brief Tugas {n}:{body}\n\n## Global Constraints (dari rencana)\n{gc}\n\n"
            f"## Review Focus (dari rencana)\n{rf}\n\n## Peta berkas (dari rencana)\n{fm}\n")
    (out / f"task-{n}-brief.md").write_text(text)
print("ok", (len(parts) - 1) // 2)
