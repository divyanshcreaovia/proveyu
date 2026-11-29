def generate(rng, h):
    L = h.lst
    M = 10**5
    tests = [h.case(L([])), h.case(L([M])), h.case(L([M, -M])), h.case(L([-M, M])), h.case(L([3, 3, 3, 3])),
             h.case(L(list(range(10, 0, -1)))), h.case(L(list(range(1, 11)))), h.case(L([2, 1, 2, 1, 2, 1]))]
    for _ in range(30):
        tests.append(h.case(L(h.ints(rng, rng.randint(1, 10), -20, 20))))
    for _ in range(12):
        tests.append(h.case(L(h.ints(rng, rng.randint(11, 1000), -M, M))))
    tests.append(h.stress(h.case(L(h.sorted_ints(rng, 5 * 10**4, -M, M)))))
    tests.append(h.stress(h.case(L(h.ints(rng, 5 * 10**4, -1000, 1000)))))
    tests.append(h.stress(h.case(L(h.ints(rng, 5 * 10**4, 0, 9)))))
    return tests
