def generate(rng, h):
    lo, hi = h.INT_MIN, h.INT_MAX
    pairs = [(0, 1), (0, -1), (0, lo), (1, -1), (-1, 1), (-1, -1), (lo, lo), (hi, hi), (hi, lo), (lo, hi), (lo, 2), (lo, -2),
             (hi, 2), (hi, -2), (hi, -hi), (lo + 1, -1), (5, 10), (-5, 10), (9, 3), (-9, 3), (9, -3), (100, 7),
             (lo, 3), (hi, 1 << 30), (lo, 1 << 30), (lo, -(1 << 30))]
    tests = [h.case(a, b) for a, b in pairs]
    for _ in range(12):
        tests.append(h.case(rng.randint(-100, 100), rng.choice([-1, 1]) * rng.randint(1, 12)))
    for _ in range(12):
        tests.append(h.case(rng.randint(lo, hi), rng.choice([-1, 1]) * rng.randint(1, 1000)))
    for _ in range(12):
        b = 0
        while b == 0:
            b = rng.randint(lo, hi)
        tests.append(h.case(rng.randint(lo, hi), b))
    # huge quotients: repeated subtraction needs about 2^31 steps
    for a, b in ((hi, 1), (lo + 1, -1), (lo, -2), (hi, -1)):
        tests.append(h.stress(h.case(a, b)))
    return tests
