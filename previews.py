# Puts the pictures that LookTest.previews has drawn into the app: English for all, Russian and Spanish of their own.
#   python3 previews.py        (needs Pillow)
import os
from PIL import Image

R = os.path.dirname(os.path.abspath(__file__))
for tag, sub in (("en", ""), ("ru", "-ru"), ("es", "-es")):
    d = f"{R}/app/src/main/res/drawable{sub}-nodpi"
    os.makedirs(d, exist_ok=True)
    for look, name in (
        ("dial", "widget"),
        ("pages", "pages"),
        ("gauges", "gauges"),
        ("horizon", "horizon"),
    ):
        Image.open(f"{R}/app/build/look/preview-{tag}-{look}.png").convert("RGBA").resize(
            (1000, 525), Image.LANCZOS
        ).save(f"{d}/preview_{name}.webp", quality=90, method=6)
