def generate(rng, h):
    L = h.lst
    tests = [h.case(L([0]), 1), h.case(L([1000, 0]), 1), h.case(L([1, 2, 3]), 3), h.case(L([1, 2, 3]), 2),
             h.case(L(list(range(1, 11))), 10), h.case(L(list(range(1, 11))), 4), h.case(L(list(range(1, 11))), 5),
             h.case(L([7, 7, 7, 7]), 2), h.case(L(list(range(1, 10))), 9)]
    for _ in range(30):
        n = rng.randint(1, 12)
        tests.append(h.case(L(h.ints(rng, n, 0, 1000)), rng.randint(1, n)))
    for _ in range(12):
        n = rng.randint(13, 1000)
        tests.append(h.case(L(h.ints(rng, n, 0, 1000)), rng.choice([2, 3, n, rng.randint(1, n)])))
    tests.append(h.stress(h.case(L(h.ints(rng, 5000, 0, 1000)), 2)))
    tests.append(h.stress(h.case(L(h.ints(rng, 5000, 0, 1000)), 5000)))
    tests.append(h.stress(h.case(L(h.ints(rng, 4999, 0, 1000)), 70)))
    tests.append(h.stress(h.case(L(h.ints(rng, 5000, 0, 1000)), 1)))
    return tests
