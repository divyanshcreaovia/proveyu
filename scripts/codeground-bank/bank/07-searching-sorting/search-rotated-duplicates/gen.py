def rot(a, k):
    return a[k:] + a[:k]


def generate(rng, h):
    M = 10**4
    tests = [h.case([1], 1), h.case([1, 1, 1, 1, 1], 1), h.case([1, 1, 1, 1, 1], 2), h.case([1, 0, 1, 1, 1], 0),
             h.case([1, 1, 1, 0, 1], 0), h.case([1, 1, 2, 1, 1, 1, 1], 2), h.case([3, 1], 1), h.case([3, 1], 2),
             h.case([-M, M], M), h.case([M, -M], -M), h.case([M, M, -M, -M], 0), h.case([2, 2, 2, 3, 2, 2], 3)]
    for _ in range(30):
        n = rng.randint(1, 10)
        a = rot(h.sorted_ints(rng, n, -4, 4), rng.randrange(n))
        tests.append(h.case(a, rng.randint(-5, 5)))
    for _ in range(8):
        n = rng.randint(100, 5000)
        a = rot(h.sorted_ints(rng, n, -M, M) if rng.random() < 0.5 else h.sorted_ints(rng, n, -3, 3), rng.randrange(n))
        x = rng.choice(a) if rng.random() < 0.5 else rng.randint(-M, M)
        tests.append(h.case(a, x))
    n = 5000
    a = [7] * n
    a[n // 2 + 3] = 9
    tests.append(h.stress(h.case(rot(sorted(a), n // 2 + 1), 9)))   # one different value among equal ones
    tests.append(h.stress(h.case([-M] * n, M)))
    a = rot(h.sorted_ints(rng, n, -M, M), 1234)
    tests.append(h.stress(h.case(a, a[0])))
    return tests
