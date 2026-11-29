def generate(rng, h):
    L = h.lst
    tests = [h.case(L([1000]), 1), h.case(L([0, 1000]), 1), h.case(L([0, 1000]), 2), h.case(L([1, 2, 3]), 2),
             h.case(L([4, 4, 4, 4]), 4), h.case(L([4, 4, 4, 4]), 1), h.case(L(list(range(10))), 10), h.case(L(list(range(10))), 5)]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(L(h.ints(rng, n, 0, 1000)), rng.randint(1, n)))
    for _ in range(12):
        n = rng.randint(11, 1000)
        tests.append(h.case(L(h.ints(rng, n, 0, 1000)), rng.choice([1, n, rng.randint(1, n)])))
    tests.append(h.stress(h.case(L(h.ints(rng, 5000, 0, 1000)), 5000)))
    tests.append(h.stress(h.case(L(h.ints(rng, 5000, 0, 1000)), 1)))
    tests.append(h.stress(h.case(L(h.ints(rng, 5000, 0, 1000)), 2500)))
    return tests
