# Makes ../flow.json: how each thin digit of the horizon flows into each other one. digits-raw.json has the middle lines of the digits, traced from digits.ttf.
#   python3 digits/make.py        (needs numpy, scipy and Pillow; digits/ways.png shows some of the ways)
import json, os, subprocess, sys

os.chdir(os.path.dirname(os.path.abspath(__file__)))
for f in ("smooth.py", "morph.py"):
    subprocess.run([sys.executable, f], check=True)
from five import five

f = json.load(open("flow.json"))
a, b, c = five(250, 1190)
f["flow"]["50"] = [
    a.round().astype(int).tolist(),
    b.round().astype(int).tolist(),
    round(float(c), 3),
]
json.dump(f, open("../flow.json", "w"), separators=(",", ":"))
