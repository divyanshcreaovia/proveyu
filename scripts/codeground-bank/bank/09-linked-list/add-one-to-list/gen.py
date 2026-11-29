def generate(rng, h):
    L = h.lst

    def num(n, nines=0):
        if n == 1:
            return [rng.randint(0, 9)]
        v = [rng.randint(1, 9)] + h.ints(rng, n - 1, 0, 9)
        for i in range(max(1, n - nines), n):
            v[i] = 9
        return v

    tests = [h.case(L([0])), h.case(L([8])), h.case(L([1, 0])), h.case(L([1, 9])), h.case(L([9, 8])), h.case(L([1, 0, 0, 9])),
             h.case(L([9, 0, 9])), h.case(L([9] * 10)), h.case(L([8] + [9] * 9)), h.case(L([1] + [0] * 9))]
    for _ in range(25):
        tests.append(h.case(L(num(rng.randint(1, 10), rng.choice([0, 0, 1, 2, 3, 10])))))
    for _ in range(12):
        n = rng.randint(11, 1000)
        tests.append(h.case(L(num(n, rng.choice([0, 1, rng.randint(2, n), n])))))
    tests.append(h.stress(h.case(L([9] * 5000))))
    tests.append(h.stress(h.case(L(num(5000, 4000)))))
    tests.append(h.stress(h.case(L(num(5000)))))
    return tests
