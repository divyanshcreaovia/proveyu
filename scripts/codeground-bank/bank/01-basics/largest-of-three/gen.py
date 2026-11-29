def generate(rng, h):
    lo, hi = h.INT_MIN, h.INT_MAX
    tests = [
        h.case(0, 0, 0), h.case(1, 2, 3), h.case(3, 2, 1), h.case(2, 3, 1), h.case(-1, -2, -3), h.case(-3, -1, -2),
        h.case(7, 7, 3), h.case(3, 7, 7), h.case(7, 3, 7), h.case(-5, 0, -5),
    ]
    # extremes: the 32-bit edges, where a careless "a - b > 0" comparison overflows
    tests.append(h.stress(h.case(lo, hi, 0)))
    tests.append(h.stress(h.case(hi, lo, hi)))
    tests.append(h.stress(h.case(lo, lo, lo)))
    tests.append(h.stress(h.case(hi, hi - 1, hi - 2)))
    for _ in range(18):
        tests.append(h.case(*h.ints(rng, 3, -100, 100)))
    for _ in range(18):
        tests.append(h.case(*h.ints(rng, 3, lo, hi)))
    return tests
