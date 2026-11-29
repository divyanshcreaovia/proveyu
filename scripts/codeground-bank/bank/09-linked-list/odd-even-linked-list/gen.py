def generate(rng, h):
    L = h.lst
    M = 10**5
    tests = [h.case(L([M])), h.case(L([1, 2])), h.case(L([-M, M, -M])), h.case(L([5, 5, 5, 5, 5, 5])),
             h.case(L(list(range(1, 11)))), h.case(L(list(range(1, 10))))]
    for n in range(1, 25):
        tests.append(h.case(L(h.ints(rng, n, -100, 100))))
    for _ in range(16):
        tests.append(h.case(L(h.ints(rng, rng.randint(25, 1000), -M, M))))
    tests.append(h.stress(h.case(L(h.ints(rng, 5000, -M, M)))))
    tests.append(h.stress(h.case(L(h.ints(rng, 4999, -M, M)))))
    return tests
