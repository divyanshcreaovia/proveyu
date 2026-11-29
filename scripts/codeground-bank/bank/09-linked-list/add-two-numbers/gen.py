def generate(rng, h):
    L = h.lst

    def num(n, nines=False):
        if n == 1:
            return [rng.randint(0, 9)]
        if nines:
            return [9] * n
        return h.ints(rng, n - 1, 0, 9) + [rng.randint(1, 9)]

    tests = [h.case(L([0]), L([0])), h.case(L([5]), L([5])), h.case(L([9]), L([1])), h.case(L([9] * 7), L([9] * 4)),
             h.case(L([1]), L([9] * 10)), h.case(L([0]), L([3, 2, 1])), h.case(L([2, 4, 3]), L([5, 6, 4])), h.case(L([1, 8]), L([0]))]
    for _ in range(30):
        tests.append(h.case(L(num(rng.randint(1, 10), rng.random() < 0.15)), L(num(rng.randint(1, 10), rng.random() < 0.15))))
    for _ in range(10):
        tests.append(h.case(L(num(rng.randint(11, 100))), L(num(rng.randint(11, 100)))))
    tests.append(h.stress(h.case(L([9] * 100), L([9] * 100))))
    tests.append(h.stress(h.case(L(num(100)), L(num(100)))))
    tests.append(h.stress(h.case(L([1] + [9] * 99), L([9] * 100))))
    return tests
