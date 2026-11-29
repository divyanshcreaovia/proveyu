def generate(rng, h):
    B = 10**9
    tests = [h.case([0], [0]), h.case([0, 0], [0, 0]), h.case([1, 2], [1, 2]), h.case([1, 2], [2, 3]), h.case([1, 3], [2, 4]),
             h.case([0, 1, 2, 3], [10, 1, 2, 3]), h.case([5, 5, 5], [5, 5, 5]), h.case([0, B], [B, B]), h.case([0, 0], [B, B]),
             h.case([1, 3, 0, 5, 8, 5], [2, 4, 6, 7, 9, 9]), h.case([10, 1, 2], [20, 5, 6])]
    for _ in range(45):
        n = rng.randint(1, 10)
        hi = rng.choice([5, 20, 100])
        st = h.ints(rng, n, 0, hi)
        en = [s + rng.randint(0, hi // 3) for s in st]
        tests.append(h.case(st, en))
    for _ in range(8):
        n = rng.randint(200, 5000)
        hi = rng.choice([10**4, 10**6, B])
        st = h.ints(rng, n, 0, hi)
        en = [min(B, s + rng.randint(0, hi // 50)) for s in st]
        tests.append(h.case(st, en))
    N = 5 * 10**4
    st = h.ints(rng, N, 0, 9900)
    tests.append(h.stress(h.case(st, [s + rng.randint(0, 99) for s in st])))
    st = list(range(N - 1, -1, -1))
    tests.append(h.stress(h.case(st, st)))  # all point meetings, distinct: every one fits
    st = h.ints(rng, N, 0, 9999)
    tests.append(h.stress(h.case(st, [9999] * N)))
    return tests
