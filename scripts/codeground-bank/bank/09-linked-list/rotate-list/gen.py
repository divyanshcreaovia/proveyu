def generate(rng, h):
    L = h.lst
    K = 2 * 10**9
    tests = [h.case(L([]), 0), h.case(L([]), K), h.case(L([1]), 0), h.case(L([1]), K), h.case(L([1, 2]), 1), h.case(L([1, 2]), 2),
             h.case(L([1, 2, 3]), 0), h.case(L([1, 2, 3]), 3), h.case(L([1, 2, 3]), 4), h.case(L([0, 1, 2]), 4),
             h.case(L([1, 2, 3, 4, 5]), 2)]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(L(h.ints(rng, n, -100, 100)), rng.choice([rng.randint(0, 2 * n), rng.randint(0, K)])))
    for _ in range(10):
        n = rng.randint(11, 500)
        tests.append(h.case(L(h.ints(rng, n, -100, 100)), rng.choice([n - 1, n, rng.randint(0, K)])))
    tests.append(h.stress(h.case(L(h.ints(rng, 500, -100, 100)), K)))
    tests.append(h.stress(h.case(L(h.ints(rng, 500, -100, 100)), K - 1)))
    tests.append(h.stress(h.case(L(h.ints(rng, 499, -100, 100)), K - 7)))
    return tests
