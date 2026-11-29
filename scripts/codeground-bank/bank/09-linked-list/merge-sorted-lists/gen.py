def generate(rng, h):
    L = h.lst
    tests = [h.case(L([-10**5]), L([10**5])), h.case(L([10**5]), L([-10**5])), h.case(L([1, 2, 3]), L([4, 5, 6])),
             h.case(L([4, 5, 6]), L([1, 2, 3])), h.case(L([2, 2, 2]), L([2, 2])), h.case(L([1, 3, 5, 7]), L([2, 4, 6, 8])),
             h.case(L([]), L([-3, -1, 0])), h.case(L([-5, 5]), L([]))]
    for _ in range(26):
        a, b = rng.randint(0, 8), rng.randint(0, 8)
        tests.append(h.case(L(h.sorted_ints(rng, a, -20, 20)), L(h.sorted_ints(rng, b, -20, 20))))
    for _ in range(14):
        a, b = rng.randint(0, 800), rng.randint(0, 800)
        tests.append(h.case(L(h.sorted_ints(rng, a, -10**5, 10**5)), L(h.sorted_ints(rng, b, -10**5, 10**5))))
    tests.append(h.stress(h.case(L(h.sorted_ints(rng, 2500, -10**5, 10**5)), L(h.sorted_ints(rng, 2500, -10**5, 10**5)))))
    tests.append(h.stress(h.case(L(list(range(-10**5, -10**5 + 2500))), L(list(range(0, 2500))))))
    tests.append(h.stress(h.case(L([7] * 2500), L([7] * 2500))))
    return tests
