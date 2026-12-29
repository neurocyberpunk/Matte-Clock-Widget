# Puts the pictures of ShowTest together: a film of one day in all four designs.
#   SHOW=1 SHOW_LANG=en ./gradlew testReleaseUnitTest --tests '*Show*Test' && python3 show.py [out.mp4]        (needs Pillow and ffmpeg)
import glob, os, subprocess, sys
from PIL import Image, ImageDraw, ImageFont, ImageFilter

R = os.path.dirname(os.path.abspath(__file__))
D = f"{R}/app/build/show/"
OUT = sys.argv[1] if len(sys.argv) > 1 else D + "show.mp4"
W, H, w, h, X = 1080, 2400, 1000, 525, 40
Y = [132 + i * (h + 33) for i in range(4)]
NAMES = ("dial", "pages", "gauges", "horizon")
# When each part begins, see ShowTest, and what is said about it.
SAY = (
    (0, "One day in 20 seconds"),
    (2.4, "A new minute: only what is new moves"),
    (6.2, "Rain"),
    (9.8, "Thunderstorm"),
    (13.4, "Clear night"),
    (17.0, "Another city: Moscow, snow"),
)
END = 20.6


def font(z):
    for f in (
        "/usr/share/fonts/opentype/inter/InterDisplay-SemiBold.otf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
        "DejaVuSans-Bold.ttf",
        "arialbd.ttf",
    ):
        try:
            return ImageFont.truetype(f, z)
        except OSError:
            pass
    return ImageFont.load_default(z)


mask = Image.new("L", (w * 4, h * 4), 0)
ImageDraw.Draw(mask).rounded_rectangle((0, 0, w * 4 - 1, h * 4 - 1), 280, fill=255)
mask = mask.resize((w, h), Image.LANCZOS)
mask.save(D + "mask.png")
g = Image.new("RGB", (2, 64))
[
    g.putpixel(
        (x, y),
        tuple(
            round(p + (q - p) * (y / 63 * 0.85 + x * 0.15))
            for p, q in zip((92, 99, 115), (124, 113, 105))
        ),
    )
    for y in range(64)
    for x in range(2)
]
g = g.resize((W, H), Image.BICUBIC)
for y in Y:
    s = Image.new("L", (W, H), 0)
    s.paste(mask.point(lambda v: v * 2 // 5), (X, y + 14))
    g.paste((0, 0, 0), (0, 0), s.filter(ImageFilter.GaussianBlur(18)))
g.save(D + "ground.png")
for i, (t, a) in enumerate(SAY):
    c = Image.new("RGBA", (W, 110), (255, 255, 255, 0))
    d = ImageDraw.Draw(c)
    f = font(42)
    d.text(((W - d.textlength(a, font=f)) / 2, 40), a, font=f, fill=(255, 255, 255, 255))
    c.save(f"{D}say{i}.png")
n = min(len(glob.glob(f"{D}{k}-*.jpg")) for k in NAMES)
assert n > 30, "no pictures: run ShowTest first"
cmd = [
    "ffmpeg",
    "-y",
    "-v",
    "error",
    "-stats",
    "-loop",
    "1",
    "-framerate",
    "30",
    "-i",
    D + "ground.png",
]
for k in NAMES:
    cmd += ["-framerate", "1000/33", "-i", f"{D}{k}-%04d.jpg"]
cmd += ["-loop", "1", "-framerate", "30", "-i", D + "mask.png"]
for i in range(len(SAY)):
    cmd += ["-loop", "1", "-framerate", "30", "-i", f"{D}say{i}.png"]
f = (
    "[5]format=gray,split=4"
    + "".join(f"[m{i}]" for i in range(4))
    + ";"
    + "".join(
        f"[{i+1}]scale={w}:{h}:flags=lanczos,format=rgba[p{i}];[p{i}][m{i}]alphamerge[w{i}];"
        for i in range(4)
    )
)
last = "0"
for i, y in enumerate(Y):
    f += f"[{last}][w{i}]overlay={X}:{y}[g{i}];"
    last = f"g{i}"
for i, (t, a) in enumerate(SAY):
    e = SAY[i + 1][0] if i + 1 < len(SAY) else END
    f += f"[{6+i}]fade=t=in:st={t+.15}:d=0.35:alpha=1,fade=t=out:st={e-.2}:d=0.3:alpha=1[s{i}];[{last}][s{i}]overlay=0:0[c{i}];"
    last = f"c{i}"
f += f"[{last}]format=yuv420p[v]"
cmd += [
    "-filter_complex",
    f,
    "-map",
    "[v]",
    "-t",
    f"{min(END,n*.033):.2f}",
    "-r",
    "30",
    "-c:v",
    "libx264",
    "-preset",
    "medium",
    "-crf",
    "20",
    "-profile:v",
    "high",
    "-movflags",
    "+faststart",
    OUT,
]
subprocess.run(cmd, check=True)
print(OUT, os.path.getsize(OUT) // 1024, "KB")
