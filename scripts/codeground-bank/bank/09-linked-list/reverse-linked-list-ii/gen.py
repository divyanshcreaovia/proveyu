def generate(rng, h):
    L = h.lst
    tests = [h.case(L([5]), 1, 1), h.case(L([3, 5]), 1, 2), h.case(L([3, 5]), 2, 2), h.case(L([1, 2, 3, 4, 5]), 2, 4),
             h.case(L([1, 2, 3, 4, 5]), 1, 5), h.case(L([1, 2, 3, 4, 5]), 1, 3), h.case(L([1, 2, 3, 4, 5]), 3, 5),
             h.case(L([-1000, 1000, 0]), 1, 2)]
    for _ in range(30):
        n = rng.randint(1, 10)
        a, b = sorted((rng.randint(1, n), rng.randint(1, n)))
        tests.append(h.case(L(h.ints(rng, n, -1000, 1000)), a, b))
    for _ in range(10):
        n = rng.randint(11, 500)
        a, b = sorted((rng.randint(1, n), rng.randint(1, n)))
        tests.append(h.case(L(h.ints(rng, n, -1000, 1000)), a, b))
    tests.append(h.stress(h.case(L(h.ints(rng, 500, -1000, 1000)), 1, 500)))
    tests.append(h.stress(h.case(L(h.ints(rng, 500, -1000, 1000)), 2, 499)))
    tests.append(h.stress(h.case(L(h.ints(rng, 500, -1000, 1000)), 500, 500)))
    return tests
