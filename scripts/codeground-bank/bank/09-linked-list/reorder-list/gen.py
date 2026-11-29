def generate(rng, h):
    L = h.lst
    tests = [h.case(L([1])), h.case(L([1, 2])), h.case(L([1, 2, 3])), h.case(L([1, 2, 3, 4])), h.case(L([1000] * 6)),
             h.case(L(list(range(1, 11)))), h.case(L(list(range(11, 0, -1)))), h.case(L([1, 1000]))]
    for n in range(1, 25):
        tests.append(h.case(L(h.ints(rng, n, 1, 1000))))
    for _ in range(16):
        tests.append(h.case(L(h.ints(rng, rng.randint(25, 1000), 1, 1000))))
    tests.append(h.stress(h.case(L(h.ints(rng, 5000, 1, 1000)))))
    tests.append(h.stress(h.case(L(h.ints(rng, 4999, 1, 1000)))))
    return tests
