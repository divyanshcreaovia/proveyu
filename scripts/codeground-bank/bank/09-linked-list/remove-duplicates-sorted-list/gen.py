def generate(rng, h):
    L = h.lst
    tests = [h.case(L([-100, -100])), h.case(L([100])), h.case(L([1, 1, 1, 1, 1])), h.case(L([1, 2, 3, 4])),
             h.case(L([-100, -100, 0, 0, 100, 100])), h.case(L([1, 2, 2])), h.case(L([1, 1, 2]))]
    for _ in range(30):
        n = rng.randint(1, 12)
        tests.append(h.case(L(h.sorted_ints(rng, n, -5, 5))))
    for _ in range(12):
        tests.append(h.case(L(h.sorted_ints(rng, rng.randint(13, 1000), -100, 100))))
    tests.append(h.stress(h.case(L(h.sorted_ints(rng, 5000, -100, 100)))))
    tests.append(h.stress(h.case(L([-7] * 5000))))
    tests.append(h.stress(h.case(L(h.sorted_ints(rng, 5000, 0, 3)))))
    return tests
