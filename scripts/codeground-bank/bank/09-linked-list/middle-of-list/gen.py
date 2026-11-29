def generate(rng, h):
    L = h.lst
    tests = [h.case(L([5])), h.case(L([1, 2, 3])), h.case(L([1, 2, 3, 4])), h.case(L([-10**5, 10**5])),
             h.case(L([10**5] * 7)), h.case(L([0] * 8)), h.case(L(list(range(1, 11)))), h.case(L(list(range(9, 0, -1))))]
    for n in range(1, 21):
        tests.append(h.case(L(h.ints(rng, n, -100, 100))))
    for _ in range(20):
        tests.append(h.case(L(h.ints(rng, rng.randint(21, 1000), -10**5, 10**5))))
    tests.append(h.stress(h.case(L(h.ints(rng, 5000, -10**5, 10**5)))))
    tests.append(h.stress(h.case(L(h.ints(rng, 4999, -10**5, 10**5)))))
    return tests
