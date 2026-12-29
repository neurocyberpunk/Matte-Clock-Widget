# 5 to 0: its upper bar is drawn in from the right, and the rest of the stroke closes to the ring. Gives the pair and the part of the stroke that the bar takes.
import json, numpy as np
from morph import *


def ring(sx, sy):  # The 0 clockwise from the point nearest to sx, sy.
    p, m, o = P[0]
    q = np.vstack([p, p[:1]]) if np.hypot(*(p[0] - p[-1])) > 1 else p
    q = q[:-1]
    i = int(np.argmin(np.hypot(q[:, 0] - sx, q[:, 1] - sy)))
    r = np.vstack([np.roll(q, -i, 0), q[i : i + 1]])
    e = r[5] - r[0]
    f = np.array([575, 716]) - r[0]
    return r if e[0] * f[1] - e[1] * f[0] < 0 else r[::-1]


def five(sx=250, sy=1190, n=40):
    p, m, _ = P[5]
    c = m[0]
    bar, rest = p[: c + 1], p[c:]
    A = (rest, [i - c for i in m[1:]])
    B = (ring(sx, sy), [])
    _, w = pair(A, B)
    la, lb = length(A[0]), length(B[0])
    r = np.r_[0, np.cumsum(np.hypot(*(np.diff(w, axis=0) * [la[-1], lb[-1]]).T))]
    r /= r[-1]
    s = list(np.linspace(0, 1, n + 1))
    for q in A[1]:
        s.append(float(np.interp(la[q] / la[-1], w[:, 0] + np.arange(len(w)) * 1e-9, r)))
    s = np.array(sorted(s))
    s = s[np.r_[True, np.diff(s) > 1e-4]]
    u = np.interp(s, r, w[:, 0])
    v = np.interp(s, r, w[:, 1])
    for q in A[1]:
        u[int(np.argmin(abs(u - la[q] / la[-1])))] = la[q] / la[-1]
    a, b = at(A[0], la, u), at(B[0], lb, v)
    k = 6
    ba = at(bar, length(bar), np.linspace(0, 1, k + 1))[:-1]
    bb = at(B[0], lb, np.linspace(0.9, 1, k + 1))[:-1]
    return np.vstack([ba, a]), np.vstack([bb, b]), length(bar)[-1] / length(p)[-1]
