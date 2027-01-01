# Writes the widget layouts, the animations, the weather icons and the texts in every language.
import math, os, random, shutil, glob, json
from texts import KEYS, T

R = "app/src/main/res/"
A = 'xmlns:android="http://schemas.android.com/apk/res/android"'


def w(p, s):
    os.makedirs(os.path.dirname(R + p), exist_ok=True)
    open(R + p, "w").write('<?xml version="1.0" encoding="utf-8"?>\n' + s + "\n")


for old in (
    glob.glob(R + "drawable/sky_*.xml")
    + glob.glob(R + "drawable/air_*.xml")
    + glob.glob(R + "drawable/num_*.xml")
    + glob.glob(R + "drawable/flow_*.xml")
    + glob.glob(R + "drawable/to_*.xml")
    + glob.glob(R + "layout/*.xml")
    + glob.glob(R + "anim/*.xml")
    + glob.glob(R + "animator/*.xml")
    + glob.glob(R + "interpolator/*.xml")
):
    os.remove(old)


# ---- What moves in a widget ----
# Android keeps every order that a widget ever got and gives it all of them again with each update, also those that did not change. So no motion may hang on an order:
# else all numbers would move each time that one of them changes. Instead a box is switched on or off. Its two sides, a and b, follow it, and their animators run only when
# that really changes, once: one side comes, the other goes. Nothing moves when a widget is built anew.
def prop(name, ms, a, b, wait=0, ease="fast_out_slow_in", unit=""):
    return f'<objectAnimator android:propertyName="{name}" android:duration="{ms}" android:startOffset="{wait}" android:valueFrom="{a}{unit}" android:valueTo="{b}{unit}" android:valueType="floatType" android:interpolator="{ease if ease[0]=="@" else "@android:interpolator/"+ease}" />'


def on(state, come, go):
    return f'<selector {A}>\n<item android:state_enabled="{state}"><set>{come}</set></item>\n<item><set>{go}</set></item></selector>'


def sides(name, come, go):
    w(f"animator/{name}_a.xml", on("true", come, go))
    w(f"animator/{name}_b.xml", on("false", come, go))


w("interpolator/settle.xml", f'<overshootInterpolator {A} android:tension="1.15" />')
SETTLE = "@interpolator/settle"
near = lambda ms, d, wait=0: prop(
    "cameraDistance", ms, round(d * 6.67), round(d * 6.67), wait, "linear", "dp"
)  # The eye is d dp away: the nearer, the deeper it looks. (Android counts this in 1/72 inch: at 3 dots per dp, 6.67 times as much.)
# All digits that roll stand in a cell 100 dp high, which is then made as large as they should be: so these ways fit every size.
UNIT, CELL = 80, 100


# The digits stand on the four faces of a drum that turns by a quarter: the old one goes over its upper edge while the new one comes round the lower one. So they never lie over each other and nothing has to be cut off.
def bez(t, x1, y1, x2, y2):
    lo, hi = 0, 1
    for _ in range(40):
        m = (lo + hi) / 2
        lo, hi = (
            (m, hi) if 3 * (1 - m) ** 2 * m * x1 + 3 * (1 - m) * m * m * x2 + m**3 < t else (lo, m)
        )
    return 3 * (1 - lo) ** 2 * lo * y1 + 3 * (1 - lo) * lo * lo * y2 + lo**3


spin = lambda t: bez(t, 0.42, 0, 0.18, 1.3)  # It goes a little too far and settles back.


def ease(name, f):
    w(
        f"interpolator/{name}.xml",
        f'<pathInterpolator {A} android:pathData="M0,0 '
        + " ".join(f"L{i/50:g},{(1 if i==50 else f(i/50)):.4f}" for i in range(1, 51))
        + '" />',
    )
    return "@interpolator/" + name


Q = math.pi / 2
TURN = ease("turn", spin)
OUT = ease("turn_out", lambda t: math.sin(Q * min(spin(t), 1)))
IN = ease(
    "turn_in",
    lambda t: 1 - math.cos(Q * spin(t)) if spin(t) <= 1 else 1 + math.sin(Q * (spin(t) - 1)),
)
DIM = ease("turn_dim", lambda t: 1 - math.cos(Q * min(spin(t), 1)))


def turn(name, t, ms, eye, far=38):
    sides(
        name,
        near(1, eye)
        + prop("translationY", ms, far, 0, t, IN, "dp")
        + prop("rotationX", ms, -90, 0, t, TURN)
        + prop("scaleX", ms, 0.9, 1, t, OUT)
        + prop("alpha", ms, 0, 1, t, OUT),
        near(1, eye)
        + prop("translationY", ms, 0, -far, t, OUT, "dp")
        + prop("rotationX", ms, 0, 90, t, TURN)
        + prop("scaleX", ms, 1, 0.9, t, DIM)
        + prop("alpha", ms, 1, 0, t, DIM),
    )


for n in range(7):
    turn(
        f"roll_{n}", n * 55, 660, 420
    )  # The digits of a temperature or of a price. n: a later start for each place further left.
for n in range(4):
    turn(
        f"drum_{n}", n * 90, 940, 330
    )  # The large digits of the time turn more slowly: their drum is heavy.


def tilt(
    n,
):  # The small plates of the price in the flip clock: the digit turns edge-on, and the next one is on its back.
    t = n * 70
    sides(
        f"tilt_{n}",
        near(1, 260)
        + prop("rotationX", 420, -90, 0, t + 190, SETTLE)
        + prop("alpha", 60, 0, 1, t + 190, "linear"),
        near(1, 260)
        + prop("rotationX", 190, 0, 90, t, "accelerate_quad")
        + prop("alpha", 40, 1, 0, t + 160, "linear"),
    )


for n in range(7):
    tilt(n)
# A picture melts into the next one: the old one stays until the new one is all there, so what is the same in both never grows pale.
sides(
    "melt",
    prop("alpha", 620, 0, 1, 0, "accelerate_decelerate"),
    prop("alpha", 380, 1, 0, 560, "accelerate_decelerate"),
)
sides("fade", prop("alpha", 600, 0, 1, 300), prop("alpha", 500, 1, 0))
sides(
    "swap",
    prop("alpha", 420, 0, 1, 0, "decelerate_quad"),
    prop("alpha", 420, 1, 0, 220, "accelerate_decelerate"),
)
sides(
    "grow",
    prop("alpha", 320, 0, 1, 640, "accelerate_decelerate"),
    prop("alpha", 260, 1, 0, 960, "accelerate_decelerate"),
)
sides(
    "soft",
    prop("scaleX", 760, 0.55, 1, 160, SETTLE)
    + prop("scaleY", 760, 0.55, 1, 160, SETTLE)
    + prop("alpha", 420, 0, 1, 160, "decelerate_quad"),
    prop("scaleX", 420, 1, 1.3) + prop("scaleY", 420, 1, 1.3) + prop("alpha", 360, 1, 0),
)
sides(
    "veil",
    prop("alpha", 1800, 0, 1, 300, "accelerate_decelerate"),
    prop("alpha", 1200, 1, 0, 0, "accelerate_decelerate"),
)
# A page of the calendar is torn off upward; the next one lay under it. That one was torn off the
# last time, so it has to be laid flat again.
sides(
    "tear",
    prop("alpha", 1, 0, 1, 0, "linear")
    + prop("rotationX", 1, 0, 0, 0, "linear")
    + prop("translationZ", 1, 0, 0, 0, "linear", "dp"),
    near(1, 520)
    + prop("translationZ", 1, 1, 1, 0, "linear", "dp")
    + prop("rotationX", 620, 0, 96, 0, "accelerate_quad")
    + prop("alpha", 200, 1, 0, 420, "linear"),
)

# A leaf of the flip clock. Each side is a whole page in two halves. When a side goes, its upper half falls toward the eye as far as the hinge, over that of the new one; then the lower half
# of the new one comes down from there, over that of the old one, and bounces twice. z: which of them lies on top.
FALL, LAND = 300, 250
END = FALL + LAND + 330
z = lambda v, ms=1, wait=0: prop("translationZ", ms, v, v, wait, "linear", "dp")
stay = lambda p, v: prop(p, 1, v, v, 0, "linear")
sides(
    "leaf_up",
    z(0) + stay("rotationX", 0) + stay("alpha", 1),
    near(1, 560)
    + z(2)
    + prop("rotationX", FALL, 0, -90, 0, "accelerate_cubic")
    + prop("alpha", 1, 1, 0, FALL, "linear"),
)
sides(
    "leaf_low",
    near(1, 560)
    + z(2)
    + prop("rotationX", LAND, 90, 0, FALL, "accelerate_decelerate")
    + prop("rotationX", 120, 0, 9, FALL + LAND, "decelerate_quad")
    + prop("rotationX", 110, 9, 0, FALL + LAND + 120, "accelerate_quad")
    + prop("rotationX", 50, 0, 2.5, FALL + LAND + 230, "decelerate_quad")
    + prop("rotationX", 50, 2.5, 0, FALL + LAND + 280, "accelerate_quad")
    + prop("alpha", 1, 0, 1, FALL, "linear"),
    z(0) + stay("rotationX", 0) + prop("alpha", 1, 1, 0, END, "linear"),
)
# The shade on them: the falling half turns out of the light, the landing one into it; the lower half of the old page lies in the shadow of what comes down.
sides("shade_up", stay("alpha", 0), prop("alpha", FALL, 0, 1, 0, "accelerate_quad"))
sides(
    "shade_low",
    prop("alpha", LAND, 1, 0, FALL, "accelerate_quad"),
    prop("alpha", FALL + LAND - 60, 0, 0.9, 60, "accelerate_quad"),
)


# These run at each change of their box, whichever way it goes, and end unseen: a light that runs along the ring into the head of the arc; one that goes round the whole clock; the light round the sun
# that swells; a glow behind the price.
def each(name, run):
    w(f"animator/{name}.xml", on("true", run, run))


each(
    "glint",
    prop("rotation", 950, -150, 0, 0, "decelerate_quad")
    + prop("alpha", 260, 0, 1, 0, "decelerate_quad")
    + prop("alpha", 420, 1, 0, 900, "accelerate_quad"),
)
each(
    "lap",
    prop("rotation", 1500, 0, 360, 0, "accelerate_decelerate")
    + prop("alpha", 240, 0, 1, 0, "decelerate_quad")
    + prop("alpha", 420, 1, 0, 1200, "accelerate_quad"),
)
each(
    "flare",
    prop("scaleX", 1300, 0.7, 1.7, 0, "decelerate_cubic")
    + prop("scaleY", 1300, 0.7, 1.7, 0, "decelerate_cubic")
    + prop("alpha", 220, 0, 0.8, 0, "decelerate_quad")
    + prop("alpha", 1000, 0.8, 0, 260, "decelerate_quad"),
)
each(
    "glow",
    prop("alpha", 260, 0, 1, 60, "decelerate_quad")
    + prop("alpha", 1500, 1, 0, 420, "accelerate_decelerate")
    + prop("scaleX", 900, 0.8, 1, 60, "decelerate_cubic"),
)

# The thin digits of the horizon: a still digit on each side of their box, and over them the one that flows. The screen itself moves that one, and where the widget is not on the screen
# (it lies on another page while the hour changes) it never begins. So after a second a still digit takes its place, seen or not.
REST = 1000
sides("rest", prop("alpha", 1, 0, 1, REST, "linear"), stay("alpha", 0))
each("pass", stay("alpha", 1) + prop("alpha", 1, 1, 0, REST, "linear"))

# ---- Weather icons: a warm layer (sun, moon, drops) and a cool one (clouds). Both are white here; the theme gives them their colours. ----
W = "#FFFFFFFF"
CLOUD = "M15,36 a8,8 0 0,1 -0.6,-15.9 a11,11 0 0,1 20.9,-1.6 a8.8,8.8 0 0,1 -0.8,17.5 z"


def circ(x, y, r):
    return f"M{x-r},{y} a{r},{r} 0 1,0 {2*r},0 a{r},{r} 0 1,0 {-2*r},0 z"


def rays(cx, cy, a, b):
    return " ".join(
        f"M{cx+a*math.cos(i*math.pi/4):.2f},{cy+a*math.sin(i*math.pi/4):.2f} L{cx+b*math.cos(i*math.pi/4):.2f},{cy+b*math.sin(i*math.pi/4):.2f}"
        for i in range(8)
    )


def fill(d, c=W, n="", x=""):
    return f'<path {n and f"""android:name="{n}" """}android:pathData="{d}" android:fillColor="{c}" {x}/>'


def stroke(d, c, wd, n="", x=""):
    return f'<path {n and f"""android:name="{n}" """}android:pathData="{d}" android:strokeColor="{c}" android:strokeWidth="{wd}" android:strokeLineCap="round" android:strokeLineJoin="round" {x}/>'


def group(n, s, extra=""):
    return f'<group android:name="{n}" {extra}>{s}</group>'


def keys(prop, ks):
    return (
        f'<propertyValuesHolder android:propertyName="{prop}" android:valueType="floatType">'
        + "".join(
            f'<keyframe android:fraction="{f}" android:value="{v}" android:interpolator="@android:interpolator/linear" />'
            for f, v in ks
        )
        + "</propertyValuesHolder>"
    )


def anim(n, ms, rep, *holders):
    return f'<target android:name="{n}"><aapt:attr name="android:animation"><objectAnimator android:duration="{ms}" android:repeatCount="{rep}" android:interpolator="@android:interpolator/linear">{"".join(holders)}</objectAnimator></aapt:attr></target>'


def avd(name, shapes, anims, size=48):
    w(
        f"drawable/{name}.xml",
        f"""<animated-vector {A} xmlns:aapt="http://schemas.android.com/aapt">
<aapt:attr name="android:drawable"><vector android:width="{size}dp" android:height="{size}dp" android:viewportWidth="{size}" android:viewportHeight="{size}">{shapes}</vector></aapt:attr>
{"".join(anims)}</animated-vector>""",
    )


def drift(n, by, ms=6000, rep="infinite"):
    return anim(n, ms, rep, keys("translateX", [(0, 0), (0.25, by), (0.5, 0), (0.75, -by), (1, 0)]))


MOON = "M30,9 a16,16 0 1,0 11,22 a13,13 0 0,1 -11,-22 z"
MID = 'android:pivotX="24" android:pivotY="24"'
turnr = anim("r", 5200, "infinite", keys("rotation", [(0, 0), (1, 45)]))
# They move as long as the home screen is in view and begin as they stand in the still pictures.
avd(
    "sky_sun_h",
    fill(circ(24, 24, 8)) + group("r", stroke(rays(24, 24, 13, 17), W, 2.6), MID),
    [turnr],
)
avd(
    "sky_moon_h",
    group("m", fill(MOON), MID),
    [
        anim(
            "m",
            7000,
            "infinite",
            keys("rotation", [(0, 0), (0.25, -9), (0.5, 0), (0.75, 9), (1, 0)]),
        )
    ],
)
back = lambda s: group(
    "b",
    s,
    'android:scaleX="0.62" android:scaleY="0.62" android:translateX="18" android:translateY="0"',
)
near = lambda: group(
    "c", group("c2", fill(CLOUD), 'android:translateX="-3" android:translateY="4"')
)
FAR = 'android:fillAlpha="0.64" '
avd(
    "sky_sun_cloud_h",
    back(fill(circ(24, 24, 9)) + group("r", stroke(rays(24, 24, 14.5, 19), W, 3.4), MID)),
    [turnr],
)
avd(
    "sky_moon_cloud_h",
    back(group("m", fill(MOON), MID)),
    [
        anim(
            "m",
            7000,
            "infinite",
            keys("rotation", [(0, 0), (0.25, -6), (0.5, 0), (0.75, 6), (1, 0)]),
        )
    ],
)
avd("sky_part_c", near(), [drift("c", 2)])
avd(
    "sky_cloud_c",
    group(
        "d",
        group(
            "d2",
            fill(CLOUD, x=FAR),
            'android:scaleX="0.7" android:scaleY="0.7" android:translateX="17" android:translateY="1"',
        ),
    )
    + near(),
    [drift("c", 2), anim("d", 6000, "infinite", keys("translateX", [(0, 0), (0.5, -4), (1, 0)]))],
)  # The far one only moves inwards: at rest it stands at the edge of the frame.
avd(
    "sky_fog_c",
    "".join(
        group(f"f{i}", stroke(d, W, 3.2, x="" if i == 1 else 'android:strokeAlpha="0.64" '))
        for i, d in enumerate(["M12,15 H36", "M7,24 H33", "M15,33 H41"])
    ),
    [drift("f0", 3), drift("f1", -4), drift("f2", 3)],
)
avd("sky_high_c", group("c", fill(CLOUD), 'android:translateY="-6"'), [drift("c", 1.2)])
# The soft shade of a cloud, for the horizon: a few wide, faint lines round its shape make a blurred edge. It drifts with the cloud.
SHADE = fill(CLOUD, x='android:fillAlpha="0.42" ') + "".join(
    stroke(CLOUD, W, wd, x='android:strokeAlpha="0.085" ') for wd in (1.2, 2.4, 3.6, 4.8, 6)
)
avd(
    "sky_part_s",
    group("c", group("c2", SHADE, 'android:translateX="-2.4" android:translateY="5.6"')),
    [drift("c", 2)],
)
avd(
    "sky_high_s",
    group("c", SHADE, 'android:translateX="0.6" android:translateY="-4.4"'),
    [drift("c", 1.2)],
)


def falls(name, shape, ms, rep):
    s = ""
    a = []
    for i, x in enumerate((15, 24, 33)):
        s += group(f"g{i}", shape(x, i))
        o = i * 0.12
        a.append(
            anim(
                f"g{i}", ms, rep, keys("translateY", [(0, 0), (0.4 + o, 7), (0.41 + o, -4), (1, 0)])
            )
        )
        a.append(
            anim(
                f"p{i}",
                ms,
                rep,
                keys(
                    ("strokeAlpha" if ms < 1500 else "fillAlpha"),
                    [(0, 1), (0.4 + o, 0), (0.41 + o, 0), (1, 1)],
                ),
            )
        )
    avd(name, s, a)


falls("sky_rain_h", lambda x, i: stroke(f"M{x},35 l-2,5", W, 2.8, f"p{i}"), 1000, "infinite")
falls("sky_snow_h", lambda x, i: fill(circ(x, 38, 1.9), n=f"p{i}"), 2600, "infinite")
avd(
    "sky_storm_h",
    stroke("M26,30 l-5,6 h6 l-5,8", W, 3, "z"),
    [
        anim(
            "z",
            3600,
            "infinite",
            keys(
                "strokeAlpha",
                [(0, 1), (0.5, 1), (0.53, 0.1), (0.58, 1), (0.62, 0.2), (0.68, 1), (1, 1)],
            ),
        )
    ],
)
avd(
    "pulse",
    group("h", fill(circ(12, 12, 5), "#59FFFFFF", "q"), 'android:pivotX="12" android:pivotY="12"'),
    [
        anim(
            "h",
            1900,
            "infinite",
            keys("scaleX", [(0, 1), (0.7, 2.2), (0.71, 1), (1, 1)]),
            keys("scaleY", [(0, 1), (0.7, 2.2), (0.71, 1), (1, 1)]),
        ),
        anim("q", 1900, "infinite", keys("fillAlpha", [(0, 1), (0.7, 0), (0.71, 0), (1, 1)])),
    ],
    24,
)
# ---- The weather over the whole widget: fields of 200 x 200 that never stand still. White here, coloured by the theme. ----
# The phone draws such a picture anew for each frame. So they are small and get their size on the screen by being stretched: the soft ones much, the fine ones a little.
ON = "infinite"


def way(prop, a, b):
    return keys(prop, [(0, a), (1, b)])


def grad(cx, cy, r, *stops):
    return (
        f'<aapt:attr name="android:fillColor"><gradient android:type="radial" android:centerX="{cx}" android:centerY="{cy}" android:gradientRadius="{r}">'
        + "".join(
            f'<item android:offset="{o}" android:color="#{round(v*255):02X}FFFFFF" />'
            for o, v in stops
        )
        + "</gradient></aapt:attr>"
    )


def puff(x, y, r, v):
    return f'<path android:pathData="{circ(x,y,r)}">{grad(x,y,r,(0,v),(.35,v*.78),(.7,v*.26),(1,0))}</path>'


def fall(name, layers):
    """Endless rain or snow: each layer is a field that moves down by its own height, with a second one above it. layers: (shapes(random), slant, milliseconds of its fall, how far and how fast it sways)."""
    out = ""
    an = []
    for i, (shape, slant, ms, by) in enumerate(layers):
        one = shape(random.Random(40 + 7 * i), slant)
        two = (
            one + f'<group android:translateX="{200*slant}" android:translateY="-200">{one}</group>'
        )
        inner = group(f"f{i}", two)
        an.append(
            anim(f"f{i}", ms, ON, way("translateX", 0, -200 * slant), way("translateY", 0, 200))
        )
        if by:
            inner = group(f"w{i}", inner)
            an.append(sway(f"w{i}", by[1], -by[0], by[0], "translateX"))
        out += inner
    avd(name, out, an, 200)


# There and back for ever, softly; the longer half of the numbers below begins at the other end, so that they do not all swing together.
def sway(n, ms, a, b, *props):
    return (
        f'<target android:name="{n}"><aapt:attr name="android:animation"><set>'
        + "".join(
            f'<objectAnimator android:propertyName="{p}" android:duration="{ms//2}" android:valueFrom="{a}" android:valueTo="{b}" android:valueType="floatType" android:repeatCount="infinite" android:repeatMode="reverse" android:interpolator="@android:interpolator/accelerate_decelerate" />'
            for p in props
        )
        + "</set></aapt:attr></target>"
    )


# Places that are spread evenly: each new one is the farthest of some tries from all that are there; the field goes on at its other side.
def spread(q, n, w=200, h=200):
    at = []
    for _ in range(n):
        at.append(
            max(
                ((q.uniform(0, w), q.uniform(0, h)) for _ in range(12)),
                key=lambda p: min(
                    (
                        min(abs(p[0] - x), w - abs(p[0] - x)) ** 2
                        + min(abs(p[1] - y), h - abs(p[1] - y)) ** 2
                        for x, y in at
                    ),
                    default=0,
                ),
            )
        )
    return at


def drops(n, long, wd, v):
    def shape(q, sl):
        return stroke(
            " ".join(
                f"M{x*(1+sl):.1f},{y:.1f} l{-sl*l:.2f},{l:.1f}"
                for x, y in spread(q, n)
                for l in [long * q.uniform(0.6, 1.25)]
            ),
            W,
            wd,
            x=f'android:strokeAlpha="{v}" ',
        )

    return shape


def flakes(n, r, v, soft=False):
    def shape(q, sl):
        at = [
            (round(x * (1 + sl), 1), round(y, 1), round(r * q.uniform(0.7, 1.3), 2))
            for x, y in spread(q, n)
        ]
        return (
            "".join(
                f'<path android:pathData="{circ(x,y,z)}">{grad(x,y,z,(0,v),(.45,v*.8),(1,0))}</path>'
                for x, y, z in at
            )
            if soft
            else fill(" ".join(circ(*p) for p in at), x=f'android:fillAlpha="{v}" ')
        )

    return shape


fall(
    "air_drizzle",
    [(drops(30, 4.5, 0.4, 0.38), 0.1, 2300, None), (drops(18, 6.5, 0.55, 0.62), 0.1, 1700, None)],
)
fall(
    "air_pour",
    [
        (drops(46, 10, 0.55, 0.4), 0.2, 1150, None),
        (drops(30, 16, 0.8, 0.6), 0.2, 820, None),
        (drops(16, 26, 1.1, 0.85), 0.2, 600, None),
    ],
)
fall(
    "air_rain",
    [
        (drops(34, 7, 0.45, 0.38), 0.16, 1500, None),
        (drops(22, 11, 0.65, 0.55), 0.16, 1050, None),
        (drops(11, 18, 0.95, 0.8), 0.16, 760, None),
    ],
)
fall(
    "air_snow",
    [
        (flakes(44, 0.5, 0.5), 0.04, 14000, (3, 5200)),
        (flakes(26, 0.95, 0.7), 0.05, 9500, (5, 6400)),
        (flakes(11, 2.7, 0.95, True), 0.06, 6400, (7, 7600)),
    ],
)
# Clouds: heaps with a bright edge that dissolve downward; the far ones slow, the near ones larger and faster. Their outline is the upper edge of some circles.
HEAPS = (
    ((-34, 4, 12), (-17, -6, 17), (6, -14, 22), (27, -3, 16), (42, 6, 10)),
    ((-26, 3, 12), (-8, -9, 18), (13, -4, 15), (29, 5, 10)),
    ((-46, 6, 9), (-29, -2, 14), (-8, -12, 20), (14, -7, 17), (33, 0, 14), (49, 7, 8)),
)


def heap(x, y, k, form, v):
    c = HEAPS[form % 3]
    c = [(-a, b, r) for a, b, r in c] if form > 2 else c
    x0 = min(a - r for a, b, r in c)
    x1 = max(a + r for a, b, r in c)
    top = min(b - r for a, b, r in c)
    low = 16
    up = [
        (
            x0 + (x1 - x0) * i / 46,
            min(
                (
                    b - math.sqrt(max(r * r - (x0 + (x1 - x0) * i / 46 - a) ** 2, 0))
                    for a, b, r in c
                    if abs(x0 + (x1 - x0) * i / 46 - a) <= r
                ),
                default=low,
            ),
        )
        for i in range(47)
    ]
    d = (
        f"M{x+x0*k:.1f},{y+low*k:.1f} "
        + " ".join(f"L{x+a*k:.1f},{y+min(b,low)*k:.1f}" for a, b in up)
        + f" L{x+x1*k:.1f},{y+low*k:.1f} z"
    )
    return (
        f'<path android:pathData="{d}"><aapt:attr name="android:fillColor"><gradient android:type="linear" android:startX="0" android:startY="{y+top*k:.1f}" android:endX="0" android:endY="{y+low*k:.1f}">'
        + "".join(
            f'<item android:offset="{o}" android:color="#{round(v*z*255):02X}FFFFFF" />'
            for o, z in ((0, 1), (0.3, 0.72), (0.65, 0.26), (1, 0))
        )
        + "</gradient></aapt:attr></path>"
    )


def twice(s, by):
    return s + f'<group android:translateX="{-by}">{s}</group>'


FAR = (
    (24, 34, 0.8, 0, 0.5),
    (98, 20, 0.62, 4, 0.42),
    (172, 44, 0.86, 2, 0.5),
    (250, 26, 0.7, 1, 0.45),
)
NEAR = ((40, 82, 1.5, 2, 0.62), (150, 58, 1.2, 3, 0.55), (238, 98, 1.6, 0, 0.62))
avd(
    "air_cloud",
    "".join(
        group(n, twice(puff(150, 20, 150, 0.2) + "".join(heap(*h) for h in l), 300))
        for n, l in (("c0", FAR), ("c1", NEAR))
    ),
    [
        anim("c0", 150000, ON, way("translateX", 0, 300)),
        anim("c1", 84000, ON, way("translateX", 0, 300)),
    ],
    200,
)


# Fog: long flat bands that slide past each other over the lower half.
def band(n, x, y, r, flat, v):
    return f'<group android:name="{n}"><group android:pivotX="{x}" android:pivotY="{y}" android:scaleY="{flat}">{puff(x,y,r,v)}</group></group>'


avd(
    "air_fog",
    "".join(
        band(f"b{i}", *b)
        for i, b in enumerate(
            (
                (40, 112, 110, 0.2, 0.5),
                (150, 134, 120, 0.17, 0.6),
                (70, 156, 130, 0.17, 0.7),
                (140, 178, 130, 0.2, 0.8),
                (60, 196, 140, 0.2, 0.85),
            )
        )
    ),
    [
        sway(f"b{i}", ms, -by, by, "translateX")
        for i, (ms, by) in enumerate(
            ((19000, 34), (23000, -40), (17000, 38), (26000, -46), (21000, 40))
        )
    ],
    200,
)


# The sun: light falls in from the upper left, as on all that is raised here, in beams that wander; dust floats in it.
def wedge(x, y, a, h, l):
    p = [
        (x + l * math.cos(math.radians(a + d)), y + l * math.sin(math.radians(a + d)))
        for d in (-h, h)
    ]
    return f"M{x},{y} L{p[0][0]:.1f},{p[0][1]:.1f} L{p[1][0]:.1f},{p[1][1]:.1f} z"


def beam(i, x, y, a, h, l, *stops):
    return group(
        f"b{i}",
        "".join(
            f'<path android:name="v{i}{j}" android:pathData="{wedge(x,y,a,h*k,l)}">{grad(x,y,l,*stops)}</path>'
            for j, k in enumerate((1.9, 1.45, 1.05, 0.65))
        ),
        f'android:pivotX="{x}" android:pivotY="{y}"',
    )


BEAMS = (
    (18, 3.4, 13000, 2.6),
    (31, 2.0, 17000, -3.2),
    (44, 4.4, 15000, 2.8),
    (58, 2.2, 19000, -3),
    (71, 3.8, 14000, 2.4),
)
SHINE = ((0, 0.15), (0.3, 0.125), (0.7, 0.055), (1, 0))
dust = [
    (x * 0.8 + 16, y * 0.75 + 30, random.Random(45 + i).uniform(0.3, 0.8), 7000 + 900 * i)
    for i, (x, y) in enumerate(spread(random.Random(5), 12))
]
avd(
    "air_beams",
    group("g", puff(0, 0, 130, 0.5), 'android:pivotX="0" android:pivotY="0"')
    + "".join(beam(i, 0, 0, a, h, 236, *SHINE) for i, (a, h, ms, by) in enumerate(BEAMS))
    + "".join(
        group(
            f"m{i}",
            fill(
                circ(round(x, 1), round(y, 1), round(r, 2)), n=f"d{i}", x='android:fillAlpha="0" '
            ),
        )
        for i, (x, y, r, ms) in enumerate(dust)
    ),
    [sway("g", 7000, 0.9, 1.08, "scaleX", "scaleY")]
    + [sway(f"b{i}", ms, -by, by, "rotation") for i, (a, h, ms, by) in enumerate(BEAMS)]
    + [
        sway(f"v{i}{j}", ms * 2 // 3, *((1, 0.35) if i % 2 else (0.35, 1)), "fillAlpha")
        for i, (a, h, ms, by) in enumerate(BEAMS)
        for j in range(4)
    ]
    + [
        x
        for i, (x0, y, r, ms) in enumerate(dust)
        for x in (
            anim(f"m{i}", ms, ON, way("translateY", 6, -26)),
            sway(f"m{i}", ms * 2 // 3, -4, 4, "translateX"),
            anim(
                f"d{i}",
                ms,
                ON,
                keys("fillAlpha", [(0, 0), (0.25, 0.8), (0.5, 0.4), (0.75, 0.85), (1, 0)]),
            ),
        )
    ],
    200,
)
# The same light round the sun of the horizon, which stands in the middle here: its rays go slowly round.
RAYS = [
    (
        k * 30 + random.Random(70 + k).uniform(-7, 7),
        random.Random(90 + k).choice((2.4, 3.4, 4.6)),
        6000 + 700 * (k * 5 % 12),
    )
    for k in range(12)
]
avd(
    "air_rays",
    group(
        "r",
        "".join(
            beam(
                k,
                100,
                100,
                a,
                h,
                98,
                (0, 0),
                (0.04, 0),
                (0.1, 0.14),
                (0.35, 0.1),
                (0.7, 0.04),
                (1, 0),
            )
            for k, (a, h, ms) in enumerate(RAYS)
        ),
        'android:pivotX="100" android:pivotY="100"',
    ),
    [anim("r", 150000, ON, way("rotation", 0, 360))]
    + [
        sway(f"v{k}{j}", ms, *((1, 0.3) if k % 2 else (0.3, 1)), "fillAlpha")
        for k, (a, h, ms) in enumerate(RAYS)
        for j in range(4)
    ],
    200,
)
# A clear night: fine stars that twinkle, a few bright ones with a halo, the pale band of the Milky Way, and now and then one that falls.
q = random.Random(9)
star = [
    (
        round(x, 1),
        round(y, 1),
        round(q.choice((0.17, 0.2, 0.24, 0.28, 0.36)), 2),
        q.randrange(2300, 5600),
    )
    for x, y in spread(q, 58, 200, 190)
]
HALO = star[3:58:11]
avd(
    "air_stars",
    "".join(
        puff(x, y, r, v)
        for x, y, r, v in (
            (168, -6, 46, 0.1),
            (128, 22, 42, 0.12),
            (88, 44, 44, 0.12),
            (48, 70, 40, 0.1),
            (10, 92, 40, 0.08),
        )
    )
    + "".join(puff(x, y, 1.7, 0.5) for x, y, r, ms in HALO)
    + "".join(
        fill(circ(x, y, r), n=f"s{i}", x='android:fillAlpha="0.7" ')
        for i, (x, y, r, ms) in enumerate(star)
    )
    + "".join(
        stroke(d, W, 0.8, n, 'android:trimPathStart="0" android:trimPathEnd="0" ')
        for n, d in (("x", "M168,8 L96,44"), ("y", "M44,4 L4,30"))
    ),
    [
        sway(f"s{i}", ms, *((1, 0.25) if i % 2 else (0.25, 1)), "fillAlpha")
        for i, (x, y, r, ms) in enumerate(star)
    ]
    + [
        anim(
            n,
            ms,
            ON,
            keys("trimPathEnd", [(0, 0), (t, 0), (t + 0.045, 1), (1, 1)]),
            keys("trimPathStart", [(0, 0), (t + 0.012, 0), (t + 0.07, 1), (1, 1)]),
            keys(
                "strokeAlpha",
                [(0, 0), (t, 0.0), (t + 0.01, 0.95), (t + 0.05, 0.7), (t + 0.07, 0), (1, 0)],
            ),
        )
        for n, ms, t in (("x", 11000, 0.22), ("y", 17000, 0.6))
    ],
    200,
)
# A thunderstorm: far away the sky lights up behind the clouds, and a bolt runs down.
BOLT = (
    "M132,-4 L118,34 L129,38 L108,78 L117,82 L92,128",
    "M58,-4 L66,26 L55,30 L70,62 L60,66 L74,96",
)


def lit(t, hi):
    return [
        (0, 0),
        (t, 0),
        (t + 0.008, hi),
        (t + 0.03, hi * 0.15),
        (t + 0.045, hi * 0.75),
        (t + 0.13, 0),
        (1, 0),
    ]


avd(
    "air_storm",
    "".join(
        f'<path android:name="l{n}" android:fillAlpha="0" android:pathData="{circ(x,10,120)}">{grad(x,10,120,(0,.5),(.4,.28),(1,0))}</path>'
        for n, x in (("a", 124), ("b", 60))
    )
    + "".join(
        stroke(d, W, wd, f"{n}{j}", 'android:strokeAlpha="0" android:trimPathEnd="0" ')
        for n, d in zip("ab", BOLT)
        for j, wd in enumerate((4, 1.2))
    ),
    [
        x
        for n, t in (("a", 0.18), ("b", 0.6))
        for x in (
            anim(f"l{n}", 9000, ON, keys("fillAlpha", lit(t, 1))),
            *(
                anim(
                    f"{n}{j}",
                    9000,
                    ON,
                    keys("strokeAlpha", lit(t, hi)),
                    keys("trimPathEnd", [(0, 0), (t, 0), (t + 0.012, 1), (1, 1)]),
                )
                for j, hi in enumerate((0.25, 1))
            ),
        )
    ],
    200,
)
w(
    "drawable/globe.xml",
    f'<vector {A} android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">'
    + stroke(circ(12, 12, 9), W, 1.9)
    + stroke("M3,12 H21 M12,3 C6.8,7.6 6.8,16.4 12,21 C17.2,16.4 17.2,7.6 12,3", W, 1.9)
    + "</vector>",
)


# The phone's own place, a city, and what opens more.
def sign(name, s, x=""):
    w(
        f"drawable/{name}.xml",
        f'<vector {A} android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24"{x}>{s}</vector>',
    )


sign(
    "here",
    f'<path android:pathData="M20.4,3.6 L3.8,10.6 L11,13 L13.4,20.2 z" android:fillColor="{W}" android:strokeColor="{W}" android:strokeWidth="1.8" android:strokeLineJoin="round" />',
)
sign(
    "pin",
    stroke("M12,21.4 C9.2,18.3 5,14 5,9.7 A7,7 0 0,1 19,9.7 C19,14 14.8,18.3 12,21.4 z", W, 2)
    + fill(circ(12, 9.7, 2.5), W),
)
sign("more", stroke("M9,5.5 L15.5,12 L9,18.5", W, 2.6), ' android:autoMirrored="true"')
w(
    "drawable/empty.xml",
    f'<shape {A}><size android:width="1dp" android:height="1dp" /><solid android:color="#00000000" /></shape>',
)
w(
    "drawable/glow.xml",
    f'<vector {A} xmlns:aapt="http://schemas.android.com/aapt" android:width="100dp" android:height="100dp" android:viewportWidth="100" android:viewportHeight="100">'
    + puff(50, 50, 50, 0.9)
    + "</vector>",
)
w(
    "drawable/frame.xml",
    f'<shape {A}><corners android:radius="@android:dimen/system_app_widget_background_radius" /><solid android:color="#00000000" /></shape>',
)
w(
    "drawable/slot.xml",
    f'<shape {A}><corners android:radius="7dp" /><solid android:color="#00000000" /></shape>',
)

# Shows a touch on a part of a widget; a round one on a clock with a round face.
for n, s in (("press", '<corners android:radius="20dp" />'), ("press_round", "")):
    w(
        f"drawable/{n}.xml",
        f'<ripple {A} android:color="#3D8A8A8A"><item android:id="@android:id/mask"><shape{"" if s else """ android:shape="oval" """}>{s}<solid android:color="#FFFFFFFF" /></shape></item></ripple>',
    )

# ---- The thin digits of the horizon: each is one stroke of a pen, and it flows into the next one. ----
# flow.json is made from the type digits.ttf: for each pair of digits the points of the first and where each of them goes in the second. A box that is switched on or off shows them:
# to_12_a goes from 1 to 2 when it is switched on, to_12_b when it is switched off. Once there, they stand still, also when they are drawn anew.
FLOW = json.load(open("flow.json"))
PEN = 'android:strokeColor="#FFFFFFFF" android:strokeWidth="145" android:strokeLineCap="round" android:strokeLineJoin="round"'


def path(p):
    """A smooth curve through the points, one piece from each to the next, so that two strokes of equally many points can flow into each other. It bends evenly where the points do, and stays sharp where they turn by more than 40 degrees."""
    p = [(x + 90, 1540 - y) for x, y in p]
    n = len(p)
    gap = [(p[i + 1][0] - p[i][0], p[i + 1][1] - p[i][1]) for i in range(n - 1)]
    far = [math.hypot(*g) for g in gap]
    way = [(g[0] / f, g[1] / f) if f else (0, 0) for g, f in zip(gap, far)]

    def bend(i):  # The direction at a point; None at the ends and at a corner.
        if i in (0, n - 1) or not far[i - 1] or not far[i]:
            return None
        (ax, ay), (bx, by) = way[i - 1], way[i]
        if ax * bx + ay * by < math.cos(math.radians(40)):
            return None
        x, y = ax * far[i] + bx * far[i - 1], ay * far[i] + by * far[i - 1]
        r = math.hypot(x, y)
        return x / r, y / r

    def even(d, w):
        k = 2 * (d[0] * w[0] + d[1] * w[1])
        return (
            k * w[0] - d[0],
            k * w[1] - d[1],
        )  # The other end of an arc that has the direction d at one end.

    at = [bend(i) for i in range(n)]
    out = f"M{p[0][0]},{p[0][1]}"
    for i in range(n - 1):
        w = way[i]
        a, b = at[i], at[i + 1]
        a, b = a or (even(b, w) if b else w), b or (even(a, w) if a else w)
        k = far[i] / 3
        out += "c" + " ".join(
            f"{round(x)},{round(y)}"
            for x, y in ((a[0] * k, a[1] * k), (gap[i][0] - b[0] * k, gap[i][1] - b[1] * k), gap[i])
        )
    return out


def pen(p, n="", x=""):
    return f'<vector {{}} android:width="133dp" android:height="164dp" android:viewportWidth="1330" android:viewportHeight="1640"><path {n and f"""android:name="{n}" """}android:pathData="{path(p)}" {PEN} {x}/></vector>'


def run(ms, ease, name, a, b, kind, wait=0):
    return f'<objectAnimator android:propertyName="{name}" android:duration="{ms}" android:startOffset="{wait}" android:valueFrom="{a}" android:valueTo="{b}" android:valueType="{kind}" android:interpolator="@android:interpolator/{ease}" />'


def film(name, p, x, *runs):
    w(
        f"drawable/{name}.xml",
        f'<animated-vector {A} xmlns:aapt="http://schemas.android.com/aapt"><aapt:attr name="android:drawable">{pen(p,"p",x).format("")}</aapt:attr><target android:name="p"><aapt:attr name="android:animation"><set>{"".join(runs)}</set></aapt:attr></target></animated-vector>',
    )


def switch(name, on, off, way, start):
    w(
        f"drawable/{name}.xml",
        f'<animated-selector {A}><item android:id="@+id/on" android:state_enabled="true" android:drawable="@drawable/{on}" /><item android:id="@+id/off" android:drawable="@drawable/{off}" /><transition android:fromId="@id/{start}" android:toId="@id/{"on" if start=="off" else "off"}" android:drawable="@drawable/{way}" /></animated-selector>',
    )


for d in range(10):
    w(f"drawable/num_{d}.xml", pen(FLOW["flow"][f"{d}{(d+1)%10}"][0]).format(A))
for k, (a, b, *cut) in FLOW[
    "flow"
].items():  # cut: so much at the beginning of the stroke is drawn in first, the bar of the 5.
    film(
        f"flow_{k}",
        a,
        'android:trimPathStart="0" ' if cut else "",
        run(880, "fast_out_slow_in", "pathData", path(a), path(b), "pathType"),
        *(
            x
            for c in cut
            for x in (
                run(270, "decelerate_quad", "trimPathStart", 0, c, "floatType"),
                run(560, "decelerate_quad", "trimPathStart", c, 0, "floatType", 270),
            )
        ),
    )
    switch(f"to_{k}_a", f"num_{k[1]}", f"num_{k[0]}", f"flow_{k}", "off")
    switch(f"to_{k}_b", f"num_{k[0]}", f"num_{k[1]}", f"flow_{k}", "on")
# The first digit of ten o'clock is written by the pen.
film(
    "flow_x1",
    FLOW["flow"]["12"][0],
    'android:trimPathEnd="0" ',
    run(760, "fast_out_slow_in", "trimPathEnd", 0, 1, "floatType"),
)
switch("to_x1_a", "num_1", "empty", "flow_x1", "off")
switch("to_x1_b", "empty", "num_1", "flow_x1", "on")

# ---- The app icon: a layer below, a layer above, and one colour for themed icons. ----
CORAL = "#FF5A36"


def vec(s):
    return f'<vector {A} android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">{s}</vector>'


hands = lambda c: stroke("M54,44 V55 L61,59", c, 3.4)
w("drawable/icon_back.xml", vec(fill("M0,0h108v108h-108z", "#FF1B1C21")))
w(
    "drawable/icon_front.xml",
    vec(
        fill(circ(54, 54, 29), "#FF0C0D10")
        + fill(circ(54, 54, 20.5), "#FF2B2D34")
        + stroke("M54,29.3 a24.7,24.7 0 1,1 -23.5,17.1", CORAL, 4.2)
        + hands("#FFF2F1EE")
    ),
)
w("drawable/icon_one.xml", vec(stroke("M54,29.3 a24.7,24.7 0 1,1 -23.5,17.1", W, 4.6) + hands(W)))
w(
    "drawable/icon.xml",
    f'<adaptive-icon {A}><background android:drawable="@drawable/icon_back" /><foreground android:drawable="@drawable/icon_front" /><monochrome android:drawable="@drawable/icon_one" /></adaptive-icon>',
)

# What stands there for a moment until the first picture of a widget is drawn: a plate with the sign of the app.
w(
    "drawable/wait.xml",
    vec(stroke("M54,29.3 a24.7,24.7 0 1,1 -23.5,17.1", "#FF3E4049", 4.6) + hands("#FF3E4049")),
)
w(
    "drawable/start.xml",
    f'<layer-list {A}><item><shape><corners android:radius="@android:dimen/system_app_widget_background_radius" /><solid android:color="#FF1B1C21" /></shape></item><item android:drawable="@drawable/wait" android:gravity="center" android:width="108dp" android:height="108dp" /></layer-list>',
)

# ---- Layouts. Every part gets its place and size from the code. ----
FULL = 'android:layout_width="match_parent" android:layout_height="match_parent"'
WRAP = 'android:layout_width="wrap_content" android:layout_height="wrap_content"'
MUTE = 'android:importantForAccessibility="no"'


def root(s, x=""):
    return f'<FrameLayout {A} android:id="@android:id/background" {FULL} android:layoutDirection="ltr" android:textDirection="ltr" {x}>\n{s}</FrameLayout>'


def img(i, x=""):
    return f'<ImageView android:id="@+id/{i}" {FULL} android:scaleType="fitXY" {MUTE} {x}/>\n'


def side(way, k):
    return (
        f'android:duplicateParentState="true" android:stateListAnimator="@animator/{way}{k and "_"+k}" '
        + ('android:alpha="0" ' if k != "a" else "")
    )


def two(i, way, kind="fitXY"):
    return (
        f'<FrameLayout android:id="@+id/{i}" {WRAP}>'
        + "".join(
            f'<ImageView android:id="@+id/{i}{k}" {FULL} android:scaleType="{kind}" {MUTE} {side(way,k)}/>'
            for k in "ab"
        )
        + "</FrameLayout>\n"
    )


def line(i, x=""):
    return (
        f'<FrameLayout android:id="@+id/{i}" {WRAP}>'
        + "".join(
            f'<TextView android:id="@+id/{i}{k}" style="@style/Line" {side("swap",k)}{x}/>'
            for k in "ab"
        )
        + "</FrameLayout>\n"
    )


def cell(i, way):
    return (
        f'<FrameLayout android:id="@+id/{i}" {WRAP}>'
        + "".join(
            f'<TextView android:id="@+id/{i}{k}" style="@style/Digit" {MUTE} {side(way,k)}/>'
            for k in "ab"
        )
        + "</FrameLayout>\n"
    )


# A number, each character in a cell of its own, counted from its end.
def cells(i, n, way="roll"):
    return "".join(cell(f"{i}{k}", f"{way}_{min(k,6)}") for k in range(n))


def count(box, i, n):
    return f'<FrameLayout android:id="@+id/{box}" {FULL}>{cells(i,n)}</FrameLayout>\n'


# Something that runs at each change of its box.
def once(i, way, x=""):
    return f'<FrameLayout android:id="@+id/{i}" {WRAP} android:clipChildren="false"><ImageView android:id="@+id/{i}0" {FULL} android:scaleType="fitXY" {MUTE} {side(way,"")}{x}/></FrameLayout>\n'


# A thin digit: the still one of each side and the one that flows, each with its shade and the stroke of the pen.
def num(i):
    pair = (
        lambda k: f'<FrameLayout android:id="@+id/{i}{k}s" {FULL} android:duplicateParentState="true" android:translationX="1.1dp" android:translationY="1.7dp" /><FrameLayout android:id="@+id/{i}{k}k" {FULL} android:duplicateParentState="true" />'
    )
    return (
        f'<FrameLayout android:id="@+id/{i}" {WRAP}>'
        + "".join(f'<FrameLayout {FULL} {side("rest",k)}>{pair(k)}</FrameLayout>' for k in "ab")
        + f'<FrameLayout {FULL} {side("pass","")}>{pair("")}</FrameLayout></FrameLayout>\n'
    )


def bar(i, d):
    return f'<ProgressBar android:id="@+id/{i}" {FULL} android:indeterminate="true" android:indeterminateOnly="true" android:indeterminateDrawable="@drawable/{d}" {MUTE} />'


SKY = [
    ("sun", "sun_h", None),
    ("moon", "moon_h", None),
    ("sun_cloud", "sun_cloud_h", "part_c"),
    ("moon_cloud", "moon_cloud_h", "part_c"),
    ("cloud", None, "cloud_c"),
    ("fog", None, "fog_c"),
    ("rain", "rain_h", "high_c"),
    ("snow", "snow_h", "high_c"),
    ("storm", "storm_h", "high_c"),
]


def sky(shade=False):
    return (
        f'<FrameLayout android:id="@+id/sky" {WRAP}>'
        + "".join(
            f'<FrameLayout android:id="@+id/s{i}" {FULL} android:visibility="gone"><FrameLayout {FULL} {side("soft","a")}>'
            + (
                bar(
                    f"s{i}s",
                    {"part_c": "sky_part_s", "cloud_c": "sky_part_s", "high_c": "sky_high_s"}[c],
                )
                if shade and c and c != "fog_c"
                else ""
            )
            + (bar(f"s{i}h", "sky_" + h) if h else "")
            + (bar(f"s{i}c", "sky_" + c) if c else "")
            + "</FrameLayout></FrameLayout>"
            for i, (_, h, c) in enumerate(SKY)
        )
        + "</FrameLayout>\n"
    )


# The weather over the whole widget: layers that come and go.
def air(n, *layers):
    return (
        f'<FrameLayout android:id="@+id/air{n}" {FULL} android:background="@drawable/frame" android:clipToOutline="true">'
        + "".join(
            f'<FrameLayout android:id="@+id/a_{k}" {WRAP} android:transformPivotX="0dp" android:transformPivotY="0dp" android:visibility="gone"><FrameLayout {FULL} {side("veil","a")}>{bar("a_"+k+"0","air_"+k)}</FrameLayout></FrameLayout>'
            for k in layers
        )
        + "</FrameLayout>\n"
    )


BACK = ("stars", "beams", "cloud")
FRONT = ("fog", "snow", "drizzle", "rain", "pour", "storm")


def hand(i):
    return f'<AnalogClock android:id="@+id/{i}" {WRAP} android:dial="@drawable/empty" android:hand_hour="@drawable/empty" android:hand_minute="@drawable/empty" android:hand_second="@drawable/empty" {MUTE} />\n'


def pulse():
    return f'<FrameLayout android:id="@+id/pulse" {WRAP}>{bar("pulse0","pulse")}</FrameLayout>\n'


def time():
    return f'<FrameLayout android:id="@+id/time" {FULL}>\n{cell("d0","drum_3")}{cell("d1","drum_2")}<TextView android:id="@+id/colon" style="@style/Digit" android:text=":" {MUTE} />\n{cell("d2","drum_1")}{cell("d3","drum_0")}</FrameLayout>\n'


# One number of the flip clock: both sides, each in two halves with a shade, and the hinge over them.
def tile(n):
    def half(h, k):
        i = n + h + k
        g, way = ("top", "up") if h == "u" else ("bottom", "low")
        return f'<FrameLayout android:id="@+id/{i}" {FULL} android:layout_gravity="{g}" {side("leaf_"+way,k)}>{img(i+"p").strip()}<ImageView android:id="@+id/{i}s" {FULL} android:scaleType="fitXY" {MUTE} android:duplicateParentState="true" android:stateListAnimator="@animator/shade_{way}_{k}" android:alpha="0" /></FrameLayout>\n'

    return f'<FrameLayout android:id="@+id/{n}" {WRAP} android:clipChildren="false"><FrameLayout android:id="@+id/{n}l" {FULL} android:clipChildren="false">\n{half("u","a")}{half("u","b")}{half("d","a")}{half("d","b")}</FrameLayout>\n<ImageView android:id="@+id/{n}x" {FULL} android:layout_gravity="center_vertical" android:scaleType="fitXY" {MUTE} /></FrameLayout>\n'


coin = line("coin", 'android:textStyle="bold" ')


# These lie over the parts that open an app: the weather, the clock and the price. The weather and the price may stand in two places.
def taps(face="press"):
    return "".join(
        f'<FrameLayout android:id="@+id/tap_{i}" {WRAP} android:background="@drawable/{face if i=="clock" else "press"}" />\n'
        for i in ("sky", "sky2", "clock", "price", "price2")
    )


TEMP = count("temp", "t", 7)
PRICE = (
    once("glow", "glow", 'android:src="@drawable/glow" ')
    + coin
    + count("move", "c", 9)
    + line("tail", 'android:textStyle="bold" ')
    + count("price", "q", 13)
)
SKYWORDS = line("place") + TEMP + line("words")
w(
    "layout/widget.xml",
    root(
        img("plate")
        + air("", *BACK, *FRONT)
        + two("arc", "grow")
        + once("glint", "glint")
        + hand("comet")
        + line("date")
        + time()
        + SKYWORDS
        + sky()
        + PRICE
        + two("spark", "melt")
        + pulse()
        + two("week", "melt")
        + taps("press_round")
    ),
)
w(
    "layout/pages.xml",
    root(
        img("plate")
        + air("", *BACK, *FRONT)
        + f'<FrameLayout android:id="@+id/drum" {WRAP} android:background="@drawable/slot" android:clipToOutline="true">\n{hand("wheel")}{img("lens")}</FrameLayout>\n'
        + tile("hh")
        + tile("mm")
        + line("half", 'android:textStyle="bold" ')
        + two("leaf", "tear")
        + SKYWORDS
        + sky()
        + PRICE
        + img("cells")
        + f'<FrameLayout android:id="@+id/flaps" {FULL}>{cells("p",7,"tilt")}</FrameLayout>\n'
        + line("unit", 'android:textStyle="bold" ')
        + two("spark", "melt")
        + pulse()
        + two("hours", "melt")
        + taps(),
        'android:clipChildren="false"',
    ),
)
dates = (
    f'<FrameLayout android:id="@+id/dates" {WRAP}>'
    + "".join(
        f'<FrameLayout {FULL} {side("fade",k)}>{line(i).strip()}</FrameLayout>'
        for i, k in (("date", "a"), ("date2", "b"))
    )
    + "</FrameLayout>\n"
)
w(
    "layout/gauges.xml",
    root(
        img("plate")
        + air("", *BACK, *FRONT)
        + two("ring", "melt")
        + once("glint", "lap")
        + dates
        + hand("hands")
        + img("cap")
        + two("arc1", "melt")
        + two("arc2", "melt")
        + SKYWORDS
        + sky()
        + PRICE
        + line("name")
        + line("range")
        + taps("press_round")
    ),
)
w(
    "layout/horizon.xml",
    root(
        img("plate")
        + air("0", "stars")
        + once("glint", "flare", 'android:src="@drawable/glow" ')
        + air("1", "rays")
        + img("sun")
        + hand("orbit")
        + sky(True)
        + air("2", "cloud")
        + two("ridge", "melt")
        + pulse()
        + air("3", *FRONT)
        + num("h1")
        + num("h2")
        + img("colon")
        + num("m1")
        + num("m2")
        + line("date")
        + SKYWORDS
        + PRICE
        + two("hours", "melt")
        + taps(),
        'android:clipChildren="false"',
    ),
)
# The picture of a widget for the question of the home screen whether to add it.
w(
    "layout/start.xml",
    f'<FrameLayout {A} android:id="@android:id/background" {FULL} android:background="@drawable/start" />',
)
w(
    "layout/sample.xml",
    f'<FrameLayout {A} android:id="@android:id/background" {FULL}><ImageView android:id="@+id/plate" {FULL} android:scaleType="fitCenter" {MUTE} /></FrameLayout>',
)


def ids(*n):
    return "intArrayOf(" + ", ".join("R.id." + x for x in n) + ")"


def row(i, n):
    return "arrayOf(" + ", ".join(ids(f"{i}{k}", f"{i}{k}a", f"{i}{k}b") for k in range(n)) + ")"


AIR = BACK + ("rays",) + FRONT
LINES = ("date", "date2", "place", "words", "coin", "tail", "name", "range", "half", "unit")
open("app/src/main/java/app/softclock/Ids.kt", "w").write(
    "package app.softclock\n\n/** The parts of the layouts that stand in rows: a box and its two sides, see gen.py, which writes this. */\nobject Ids {\n"
    + f"""    val TIME = {row('d',4)}
    val TEMP = {row('t',7)}
    val MOVE = {row('c',9)}
    val PRICE = {row('q',13)}
    val FLAPS = {row('p',7)}
    /** The thin digits: the box; the shade and the stroke of the one that flows, then of the still ones of both sides. */
    val THIN = arrayOf({', '.join(ids(i,*(i+k+x for k in ('','a','b') for x in 'sk')) for i in ('h1','h2','m1','m2'))})
    val PAGES = {ids(*(f's{i}' for i in range(9)))}
    /** The weather all over a widget, each layer with what moves in it. */
    val AIR = mapOf({', '.join(f'"{k}" to {ids("a_"+k,"a_"+k+"0")}' for k in AIR)})
    val LINES = mapOf({', '.join(f'R.id.{i} to {ids(i,i+"a",i+"b")}' for i in LINES)})
"""
    + "}\n"
)

# ---- Widgets for the picker of the phone: name of the layout, picture and cells. ----
for f, lay, cw, ch in (
    ("widget_info", "widget", 4, 4),
    ("pages_info", "pages", 4, 2),
    ("gauges_info", "gauges", 4, 2),
    ("horizon_info", "horizon", 4, 3),
):
    w(
        f"xml/{f}.xml",
        f"""<appwidget-provider {A}
    android:initialLayout="@layout/start" android:previewImage="@drawable/preview_{lay}"
    android:minWidth="250dp" android:minHeight="110dp" android:minResizeWidth="180dp" android:minResizeHeight="110dp"
    android:targetCellWidth="{cw}" android:targetCellHeight="{ch}" android:resizeMode="horizontal|vertical"
    android:configure="app.softclock.CoinActivity" android:widgetFeatures="reconfigurable|configuration_optional"
    android:updatePeriodMillis="1800000" android:widgetCategory="home_screen" android:description="@string/about" />""",
    )

# ---- Texts ----
for old in glob.glob(R + "values*/strings.xml"):
    os.remove(old)


def esc(s):
    return s.replace("&", "&amp;").replace("<", "&lt;").replace("'", "\\'").replace('"', '\\"')


DIRS = {
    "en": ["values"],
    "he": ["values-iw", "values-he"],
    "id": ["values-in", "values-id"],
    "zh-CN": ["values-zh-rCN"],
    "zh-TW": ["values-zh-rTW"],
}  # Android looks for Hebrew and Indonesian under their old codes.
for tag, (name, rows) in T.items():
    for d in DIRS.get(tag, ["values-" + tag]):
        w(
            d + "/strings.xml",
            "<resources>\n"
            + f'    <string name="tag">{tag}</string>\n'
            + "".join(f'    <string name="{k}">{esc(v)}</string>\n' for k, v in zip(KEYS, rows))
            + "</resources>",
        )
w(
    "values/tongues.xml",
    '<resources>\n    <string-array name="tongues" translatable="false">\n'
    + "".join(f"        <item>{t}|{n}</item>\n" for t, (n, _) in T.items())
    + "    </string-array>\n</resources>",
)
w(
    "xml/locales.xml",
    f"<locale-config {A}>\n"
    + "".join(f'    <locale android:name="{t}" />\n' for t in T)
    + "</locale-config>",
)
print("done:", len(T), "languages")
