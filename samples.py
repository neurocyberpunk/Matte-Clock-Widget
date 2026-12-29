# Makes the prices for the tests and the pictures: a made-up year of a coin, in the form in which Kraken writes its candles.
#   python3 samples.py
import json, math, random

random.seed(20813)
NOW = 1798252860  # The moment in which the tests live; weather.json belongs to it too.
LAST, BEFORE = 48894.08, 49689.20  # The price now and that of 24 hours ago.
# Where the price goes in the long run: days ago, price.
WAY = [
    (372, 62000),
    (320, 71500),
    (250, 58200),
    (190, 67400),
    (130, 57100),
    (80, 61300),
    (40, 54800),
    (30, 52600),
    (17, 45900),
    (9, 47300),
    (4, 50400),
    (1, BEFORE),
    (0, LAST),
]
HOURS = 372 * 24
end = NOW // 3600 * 3600 + 3600  # The candle that runs ends here.


def way(ago):
    for (a, p), (b, q) in zip(WAY, WAY[1:]):
        if a >= ago >= b:
            x = (a - ago) / (a - b)
            return p + (q - p) * (x * x * (3 - 2 * x))


close, noise = [], 0.0
for i in range(HOURS + 1):
    ago = (HOURS - i) / 24
    noise = noise * 0.975 + random.gauss(0, 0.0034)
    calm = (
        min(1, ago * 6) if ago < 0.5 else min(1, abs(ago - 1) * 6)
    )  # No noise at the two fixed prices.
    close.append(way(ago) * (1 + noise * calm))
hours = []  # start, first, highest, lowest, last
for i in range(1, HOURS + 1):
    a, b = close[i - 1], close[i]
    up, down = (abs(random.gauss(0, 0.0016)) + 0.0004 for _ in range(2))
    hours.append((end - (HOURS - i + 1) * 3600, a, max(a, b) * (1 + up), min(a, b) * (1 - down), b))


def write(name, size, count):
    by = {}
    for h in hours:
        by.setdefault(h[0] // (size * 3600) * size * 3600, []).append(h)
    rows = [
        [
            t,
            *(
                f"{x:.1f}" if x != LAST else f"{x}"
                for x in (c[0][1], max(x[2] for x in c), min(x[3] for x in c), c[-1][4])
            ),
            f"{sum(x[4] for x in c) / len(c):.1f}",
            f"{sum(80 + 400 * abs(math.sin(x[0])) for x in c):.4f}",
            100 * len(c),
        ]
        for t, c in sorted(by.items())
    ]
    json.dump(
        rows[-count:], open(f"app/src/test/resources/{name}.json", "w"), separators=(",", ":")
    )
    print(name, len(rows[-count:]), rows[-1])


write("price", 1, 350)
write("price-6", 6, 140)
write("price-24", 24, 370)
