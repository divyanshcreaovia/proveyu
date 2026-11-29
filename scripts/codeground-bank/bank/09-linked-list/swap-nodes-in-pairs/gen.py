def generate(rng, h):
    L = h.lst
    tests = [h.case(L([])), h.case(L([0])), h.case(L([0, 100])), h.case(L([1, 2, 3])), h.case(L([1, 2, 3, 4])),
             h.case(L([7, 7, 7, 7, 7])), h.case(L(list(range(1, 11))))]
    for n in range(1, 31):
        tests.append(h.case(L(h.ints(rng, n, 0, 100))))
    for _ in range(10):
        tests.append(h.case(L(h.ints(rng, rng.randint(31, 100), 0, 100))))
    tests.append(h.stress(h.case(L(h.ints(rng, 100, 0, 100)))))
    tests.append(h.stress(h.case(L(h.ints(rng, 99, 0, 100)))))
    return tests
