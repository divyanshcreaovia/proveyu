def generate(rng, h):
    M = 10 ** 4
    t = [h.case([0]), h.case([M]), h.case([-M]), h.case([-1, -1]), h.case([-2, -1]), h.case([-1, -2]), h.case([M, -M, M]),
         h.case([-M, M, -M]), h.case([1, 2, 3, 4]), h.case([-4, -3, -2, -1]), h.case([3, -4, 5]), h.case([5, -4, 3]),
         h.case([1, -1, 1, -1, 1]), h.case([0, 0, 0]), h.case([-5, 0, -5])]
    for _ in range(36):
        n = rng.randint(1, 10)
        lo, hi = rng.choice([(-5, 5), (-10, 3), (-M, M)])
        t.append(h.case(h.ints(rng, n, lo, hi)))
    for _ in range(6):
        n = rng.randint(100, 600)
        lo, hi = rng.choice([(-M, M), (-M, M // 2), (-100, 120)])
        t.append(h.case(h.ints(rng, n, lo, hi)))
    N = 10 ** 5
    t.append(h.stress(h.case(h.ints(rng, N, -M, M))))
    t.append(h.stress(h.case([M] * 90000)))                    # 9 x 10^8: the largest answer
    t.append(h.stress(h.case([-M] * 80000)))                   # all negative
    t.append(h.stress(h.case(h.ints(rng, 80000, -M, M // 5))))
    return t
