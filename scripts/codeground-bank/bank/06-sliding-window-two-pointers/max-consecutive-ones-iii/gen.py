def generate(rng, h):
    N = 10 ** 5
    tests = [h.case([0], 0), h.case([1], 0), h.case([0, 0, 0], 0), h.case([1, 1, 1], 0), h.case([0, 0, 0], 3),
             h.case([1, 1, 1, 0, 0, 0, 1, 1, 1, 1, 0], 2), h.case([0, 0, 1, 1, 0, 0, 1, 1, 1, 0, 1, 1, 0, 0, 0, 1, 1, 1, 1], 3),
             h.case([1, 0, 1, 0, 1], 1), h.case([0, 1, 1, 1, 0], 0), h.case([1, 0, 0, 1], 1), h.case([0, 1], 2), h.case([1, 0, 1, 1, 0, 1], 5)]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 0, 1), rng.randint(0, n)))
    for _ in range(10):
        n = rng.randint(100, 600)
        p = rng.random()
        tests.append(h.case([1 if rng.random() < p else 0 for _ in range(n)], rng.randint(0, n // 5)))
    tests.append(h.stress(h.case([1] * N, 0)))
    tests.append(h.stress(h.case([0] * N, N // 2)))
    tests.append(h.stress(h.case(h.ints(rng, N, 0, 1), N // 3)))
    tests.append(h.stress(h.case([1 if rng.random() < 0.9 else 0 for _ in range(N)], 100)))
    return tests
