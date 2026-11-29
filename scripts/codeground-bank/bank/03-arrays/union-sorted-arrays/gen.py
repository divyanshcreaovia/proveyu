def generate(rng, h):
    M = 10 ** 4
    t = [h.case([0], [0]), h.case([-M], [M]), h.case([M], [-M]), h.case([1, 1, 1], [1]), h.case([1, 2, 3], [4, 5, 6]),
         h.case([4, 5, 6], [1, 2, 3]), h.case([1, 3, 5], [2, 4, 6]), h.case([1, 2, 3], [1, 2, 3]),
         h.case([2, 2, 2], [1, 1, 3, 3]), h.case([-M, -M, M], [-M, M, M])]
    for _ in range(36):
        lo, hi = rng.choice([(-3, 3), (-20, 20), (-M, M)])
        t.append(h.case(h.sorted_ints(rng, rng.randint(1, 8), lo, hi), h.sorted_ints(rng, rng.randint(1, 8), lo, hi)))
    for _ in range(5):
        lo, hi = rng.choice([(-100, 100), (-M, M)])
        t.append(h.case(h.sorted_ints(rng, rng.randint(100, 2000), lo, hi), h.sorted_ints(rng, rng.randint(1, 2000), lo, hi)))
    N = 5 * 10 ** 4
    t.append(h.stress(h.case(h.sorted_ints(rng, N, -M, M), h.sorted_ints(rng, N, -M, M))))
    t.append(h.stress(h.case(h.sorted_ints(rng, N, 1, M), h.sorted_ints(rng, N, -M, 0))))
    a = h.sorted_ints(rng, N, -M, M)
    t.append(h.stress(h.case(a, a)))
    return t
