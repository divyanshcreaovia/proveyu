def generate(rng, h):
    B = 10 ** 9
    tests = [h.case([5], 10), h.case([5, 5], 10), h.case([0] * 10, 0), h.case([B, B], 2 * B), h.case([-B, -B, -B], -2 * B),
             h.case([B, -B], 0), h.case([1, 2, 3, 4, 5, 6], 7), h.case([3, 3, 3, 4, 4], 7), h.case([1, 1, 1], 3),
             h.case([-1, 1, -1, 1, 0], 0)]
    for _ in range(34):
        n = rng.randint(1, 10)
        lo = rng.choice([3, 10])
        v = h.ints(rng, n, -lo, lo)
        tests.append(h.case(v, rng.randint(-2 * lo, 2 * lo)))
    for _ in range(4):
        v = h.ints(rng, rng.randint(2, 10), -B, B)
        tests.append(h.case(v, rng.choice([v[0] + v[-1], rng.randint(-2 * B, 2 * B)])))
    for _ in range(10):
        n = rng.randint(100, 5000)
        lo = rng.choice([10, 1000, B])
        v = h.ints(rng, n, -lo, lo)
        tests.append(h.case(v, v[0] + v[1]))
    tests.append(h.stress(h.case([0] * 100000, 0)))             # 4999950000 pairs: needs a 64-bit count
    tests.append(h.stress(h.case(h.ints(rng, 90000, 0, 9999), 9999)))
    v = h.ints(rng, 40000, -B, B)
    tests.append(h.stress(h.case(v, v[7] + v[-3])))
    return tests
