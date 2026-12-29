# How each digit flows into each other one: finds which part of the one stroke becomes which part of the other. Writes flow.json and a sheet of the ways between.
import json, numpy as np, sys

D = {int(k): v for k, v in json.load(open("digits.json")).items()}
# The cells: the digits stand with their own widths, but a thin 1 gets a little more air and a wide 0 a little less, so that a change of the last one shifts nothing much.
CELL = {0: 1150, 1: 860, 2: 984, 3: 1000, 4: 1080, 5: 1030, 6: 1040, 7: 930, 8: 1038, 9: 1048}


def build(d):
    v = D[d]
    p = np.array(v["p"], float)
    p[:, 0] += (CELL[d] - v["w"]) / 2
    m = list(v["c"])
    if d == 4:  # The slanting stroke starts a little left of the stem.
        i, j = m[0], m[1]
        a = np.array([p[i][0] - 38, 1370])
        b = p[j] + np.array([12, 0])
        n = j - i
        p[i + 1 : j + 1] = a + (b - a) * np.linspace(0, 1, n)[:, None]
        m = [i, i + 1] + m[1:]
    return p, m, v["o"]


P = {d: build(d) for d in D}


def length(p):
    return np.r_[0, np.cumsum(np.hypot(*np.diff(p, axis=0).T))]


def at(p, l, s):
    return np.stack([np.interp(s * l[-1], l, p[:, i]) for i in (0, 1)], 1)


def variants(d):
    p, m, o = P[d]
    out = []
    if o:
        q = np.vstack([p, p[:1]]) if np.hypot(*(p[0] - p[-1])) > 1 else p
        q = q[:-1]
        n = len(q)
        for k in range(24):
            i = k * n // 24
            r = np.vstack([np.roll(q, -i, 0), q[i : i + 1]])
            out += [(r, []), (r[::-1], [])]
    else:
        out = [(p, m), (p[::-1], [len(p) - 1 - i for i in m])]
    if d == 6:  # Or the round part the other way.
        l = length(p)
        i = next(i for i in range(1, len(p)) if abs(p[i][1] - 470) < 3 and p[i][0] < 500)
        r = np.vstack([p[: i + 1], p[i + 1 :][::-1]])
        out += [(r, []), (r[::-1], [])]
    if d == 9:
        i = max(i for i in range(len(p)) if abs(p[i][1] - 960) < 3 and p[i][0] > 500)
        r = np.vstack([p[:i][::-1], p[i:]])
        out += [(r, []), (r[::-1], [])]
    return out


M = 110
U = np.linspace(0, 1, M + 1)


def turned(p):
    t = np.gradient(p, axis=0)
    return t / np.maximum(np.hypot(*t.T), 1e-6)[:, None]


def pair(A, B):
    a = at(A[0], length(A[0]), U)
    b = at(B[0], length(B[0]), U)
    ta, tb = turned(a), turned(b)
    c = ((a[:, None] - b[None]) ** 2).sum(-1) / 500**2 + 0.35 * (1 - ta @ tb.T)
    best = np.full((M + 1, M + 1), 1e9)
    back = np.zeros((M + 1, M + 1), int)
    best[0, 0] = c[0, 0]
    for i in range(M + 1):
        for j in range(M + 1):
            if i | j == 0:
                continue
            o = (
                best[i - 1, j - 1] + c[i, j] * 1.4 if i and j else 1e9,
                best[i - 1, j] + c[i, j] * 1.0 + 0.07 if i else 1e9,
                best[i, j - 1] + c[i, j] * 1.0 + 0.07 if j else 1e9,
            )
            k = int(np.argmin(o))
            best[i, j] = o[k]
            back[i, j] = k
    i = j = M
    way = [(1.0, 1.0)]
    while i | j:
        k = back[i, j]
        i, j = (i - 1, j - 1) if k == 0 else (i - 1, j) if k == 1 else (i, j - 1)
        way.append((U[i], U[j]))
    return best[M, M], np.array(way[::-1])


def quick(A, B):
    a = at(A[0], length(A[0]), U[::4])
    b = at(B[0], length(B[0]), U[::4])
    return ((a - b) ** 2).sum(-1).mean()


def flow(x, y, n=46):
    va, vb = variants(x), variants(y)
    c = sorted(((quick(A, B), i, j) for i, A in enumerate(va) for j, B in enumerate(vb)))[:6]
    e, i, j, w = min(((*pair(va[i], vb[j])[:1], i, j, None) for _, i, j in c), key=lambda t: t[0])
    _, w = pair(va[i], vb[j])
    A, B = va[i], vb[j]
    la, lb = length(A[0]), length(B[0])
    r = np.r_[0, np.cumsum(np.hypot(*(np.diff(w, axis=0) * [la[-1], lb[-1]]).T))]
    r /= r[-1]
    s = list(np.linspace(0, 1, n + 1))
    # The corners of both must be hit exactly.
    for m, l, k in ((A[1], la, 0), (B[1], lb, 1)):
        for q in m:
            s.append(float(np.interp(l[q] / l[-1], w[:, k] + np.arange(len(w)) * 1e-9, r)))
    s = np.array(sorted(s))
    s = s[np.r_[True, np.diff(s) > 1e-4]]
    u = np.interp(s, r, w[:, 0])
    v = np.interp(s, r, w[:, 1])
    for m, l, z in ((A[1], la, u), (B[1], lb, v)):
        for q in m:
            z[int(np.argmin(abs(z - l[q] / l[-1])))] = l[q] / l[-1]
    return at(A[0], la, u), at(B[0], lb, v), e


if __name__ == "__main__":
    out = {}
    for x in range(10):
        for y in range(10):
            if x != y:
                a, b, e = flow(x, y)
                out[f"{x}{y}"] = [a.round().astype(int).tolist(), b.round().astype(int).tolist()]
    json.dump({"cell": CELL, "flow": out}, open("flow.json", "w"), separators=(",", ":"))
    import os

    print(len(out), os.path.getsize("flow.json"), max(len(v[0]) for v in out.values()))
    from PIL import Image, ImageDraw

    def frame(a, b, t):
        p = np.array(a) * (1 - t) + np.array(b) * t
        im = Image.new("L", (330, 410), 20)
        d = ImageDraw.Draw(im)
        q = [((x + 90) / 4, (1540 - y) / 4) for x, y in p]
        d.line(q, fill=240, width=36)
        [d.ellipse((x - 18, y - 18, x + 18, y + 18), fill=240) for x, y in q]
        return im.resize((165, 205), Image.LANCZOS)

    ways = [
        "01",
        "12",
        "23",
        "34",
        "45",
        "56",
        "67",
        "78",
        "89",
        "90",
        "50",
        "30",
        "20",
        "21",
        "14",
        "07",
    ]
    T = (0, 0.12, 0.25, 0.38, 0.5, 0.62, 0.75, 0.88, 1)
    o = Image.new("L", (2 * (9 * 165 + 20), 8 * 205), 60)
    for k, w in enumerate(ways):
        for i, t in enumerate(T):
            o.paste(frame(*out[w], t), ((k // 8) * (9 * 165 + 20) + i * 165, k % 8 * 205))
    o.save("ways.png")
