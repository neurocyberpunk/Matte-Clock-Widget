# The traced middle lines tremble by a dot or two. Lays an even curve through each part between two corners, and writes digits.json anew.
import json, numpy as np
from scipy.interpolate import splprep, splev

D = json.load(open("digits-raw.json"))
out = {}
# How far the curve may leave the traced points, in units of the type (2000 = the height of a line); how much of the ends of a part is left as it is.
SOFT = {"0": 1.0, "2": 2.2, "3": 2.4, "5": 2.4, "6": 0.35, "8": 0.8, "9": 0.35}


def even(p, s, ring=False):
    p = p[np.r_[True, np.hypot(*np.diff(p, axis=0).T) > 0.05]]
    if len(p) < 8:
        return p
    l = np.r_[0, np.cumsum(np.hypot(*np.diff(p, axis=0).T))]
    n = max(12, int(l[-1] / 6))
    t = np.linspace(0, l[-1], n)
    q = np.stack([np.interp(t, l, p[:, i]) for i in (0, 1)], 1)
    if ring:
        q[-1] = q[0]
    w = np.ones(n)
    w[[0, -1]] = 200 if not ring else 1
    k, u = splprep(q.T, w=w, s=n * s * s, per=ring, k=3 if ring else 4)
    f = np.linspace(0, 1, max(24, int(l[-1] / 4)))
    return np.stack(splev(f, k), 1)


def bez(a, b, c, d, n):
    t = np.linspace(0, 1, n)[:, None]
    return (1 - t) ** 3 * a + 3 * t * (1 - t) ** 2 * b + 3 * t * t * (1 - t) * c + t**3 * d


BOW = 150


def straight(
    p, i, j, a, b
):  # The points i to j lie on a line that goes through those of them whose height is between a and b.
    q = p[i:j]
    q = q[(q[:, 1] > a) & (q[:, 1] < b)]
    k, m = np.polyfit(q[:, 1], q[:, 0], 1)
    p[i:j, 0] = k * p[i:j, 1] + m
    return p


for d, v in D.items():
    p = np.array(v["p"], float)
    c = v["c"]
    s = SOFT.get(d, 0)
    if (
        d == "2"
    ):  # The slanting part is straight down to the corner, where the traced line has a hook.
        i = next(i for i in range(c[0]) if p[i][1] < 560 and p[i][0] < 700)
        p = straight(p, i, c[0] + 1, 300, 560)
        p[c[0] :, 1] = 71
        p = np.vstack(
            [
                p[: c[0]],
                [
                    [
                        p[c[0] - 1][0]
                        + (71 - p[c[0] - 1][1])
                        * (p[c[0] - 1][0] - p[i][0])
                        / (p[c[0] - 1][1] - p[i][1]),
                        71,
                    ]
                ],
                p[c[0] + 3 :],
            ]
        )
    if not s:
        out[d] = v
        continue
    if v["o"] and d == "0":
        q = even(np.vstack([p, p[:1]]), s, True)[:-1]
        out[d] = {**v, "p": q.round(2).tolist()}
        continue
    cut = [0] + c + [len(p) - 1]
    parts = [even(p[a : b + 1], s) for a, b in zip(cut, cut[1:])]
    at = []
    q = parts[0]
    for x in parts[1:]:
        at.append(len(q) - 1)
        q = np.vstack([q, x[1:]])
    if d == "2":  # Down to the corner the slanting part is straight.
        e = at[0]
        n = 130
        a = q[e - n]
        line = np.linspace(0, 1, n + 1)[:, None] * (q[e] - a) + a
        m = 46
        old = q[e - n - m : e - n + m + 1].copy()
        q[e - n : e + 1] = line
        t = q[e] - a
        t /= np.hypot(*t)
        b0, b3 = old[0], q[e - n + m]
        t0 = old[1] - old[0]
        t0 /= np.hypot(*t0)
        k = np.hypot(*(b3 - b0)) / 3
        q[e - n - m : e - n + m + 1] = bez(b0, b0 + t0 * k, b3 - t * k, b3, 2 * m + 1)
    if d == "3":  # Both bows run level into the bar in the middle, which is straight.
        e = at[0]
        y = q[e][1]
        x = q[e][0]
        u = int(np.argmax(q[:e, 0]))
        l = e + int(np.argmax(q[e:, 0]))
        bx = x + 95
        bow = lambda i, h: bez(
            q[i], q[i] + np.array([0, h]), np.array([bx + BOW, y]), np.array([bx, y]), 70
        )
        a = bow(u, -(q[u][1] - y) * 0.62)
        b = bow(l, (y - q[l][1]) * 0.62)[::-1]
        bar = np.stack([np.linspace(bx, x, 24), np.full(24, y)], 1)
        q = np.vstack([q[:u], a, bar[1:], bar[::-1][1:], b[1:], q[l + 1 :]])
        at = [u + len(a) + len(bar) - 2]
    out[d] = {**v, "p": q.round(2).tolist(), "c": at}
    far = np.hypot(*(np.array(q)[:, None] - p[None, ::4]).transpose(2, 0, 1)).min(1)
    print(
        d, "leaves the traced line by at most", far.max().round(1), "parts", [len(x) for x in parts]
    )
json.dump(out, open("digits.json", "w"))
