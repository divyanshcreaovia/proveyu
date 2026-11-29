def generate(rng, h):
    T = 2 ** 20 - 1
    tests = [h.case([0], 0), h.case([5], 5), h.case([5], 0), h.case([T], T), h.case([T, T], 0), h.case([0] * 10, 0),
             h.case([1, 2, 3, 4, 5, 6, 7], 7), h.case([7] * 9, 7), h.case([1, 1, 1, 1], 1), h.case([T, 0, T], T)]
    for _ in range(36):
        n = rng.randint(1, 10)
        hi = rng.choice([1, 3, 7, 15, T])
        v = h.ints(rng, n, 0, hi)
        i = rng.randrange(n)
        x = 0
        for t in v[i:rng.randint(i, n - 1) + 1]:
            x ^= t
        tests.append(h.case(v, rng.choice([x, rng.randint(0, hi)])))
    for _ in range(10):
        n = rng.randint(100, 1000)
        hi = rng.choice([3, 63, T])
        tests.append(h.case(h.ints(rng, n, 0, hi), rng.randint(0, hi)))
    n = 100000
    tests.append(h.stress(h.case([0] * n, 0)))                       # 5000050000 subarrays: a 64-bit count
    tests.append(h.stress(h.case(h.ints(rng, n, 0, 1023), 512)))
    tests.append(h.stress(h.case(h.ints(rng, 50000, 0, T), T)))
    return tests
