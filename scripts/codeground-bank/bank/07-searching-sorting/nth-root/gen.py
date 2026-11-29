M = 10**9


def iroot(n, m):
    x = int(round(m ** (1.0 / n)))
    while x ** n > m:
        x -= 1
    while (x + 1) ** n <= m:
        x += 1
    return x


def generate(rng, h):
    tests = [h.case(1, 1), h.case(30, 1), h.case(1, M), h.case(2, 1), h.case(2, 2), h.case(2, 4), h.case(2, 999950884),
             h.case(2, 999950883), h.case(2, 999950885), h.case(3, M), h.case(3, 999999999), h.case(9, M), h.case(29, 2),
             h.case(30, 2), h.case(30, M), h.case(5, 3125), h.case(5, 3124), h.case(4, 923521), h.case(6, 887503681),
             h.case(18, 387420489), h.case(19, 1162261467 // 3), h.case(7, 2 ** 28), h.case(28, 2 ** 28), h.case(15, 32768)]
    for _ in range(25):
        n = rng.randint(2, 30)
        x = rng.randint(1, iroot(n, M))
        tests.append(h.case(n, x ** n))
    for _ in range(20):
        n = rng.randint(1, 30)
        m = rng.randint(1, M) if rng.random() < 0.5 else min(M, max(1, rng.randint(1, iroot(n, M)) ** n + rng.choice([-1, 1])))
        tests.append(h.case(n, m))
    # n = 1 with m near 10^9: trying x = 1, 2, 3, ... takes about 10^9 steps
    tests.append(h.stress(h.case(1, M)))
    tests.append(h.stress(h.case(1, M - 1)))
    tests.append(h.stress(h.case(1, 999999937)))
    tests.append(h.stress(h.case(1, 987654321)))
    return tests
