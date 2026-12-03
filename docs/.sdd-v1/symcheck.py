"""Static cross-check helper for session 6 (no Gradle): referenced drawables / strings exist."""
import glob
import os
import re
import sys

root = sys.argv[1] if len(sys.argv) > 1 else "app/src"
used, icons, strings = set(), set(), set()
for f in glob.glob(root + "/**/*.kt", recursive=True):
    s = open(f, encoding="utf-8").read()
    used |= set(re.findall(r"drawable\.(ic_[a-z0-9_]+)", s))
    icons |= set(re.findall(r'iconRes\(\w+, "([a-z0-9_]+)"', s))
    strings |= set(re.findall(r"R\.string\.([a-z0-9_]+)", s))
have = {os.path.splitext(x)[0] for x in os.listdir(root + "/main/res/drawable")}
sx = open(root + "/main/res/values/strings.xml", encoding="utf-8").read()
have_s = set(re.findall(r'name="([a-z0-9_]+)"', sx))
print("missing R.drawable:", sorted(used - have))
print("missing iconRes:", sorted({"ic_" + i for i in icons} - have))
print("missing R.string:", sorted(strings - have_s))
