def generate(rng, h):
    M = 10 ** 5
    t = [h.case([0]), h.case([M]), h.case([-M]), h.case([5, 5]), h.case([5, 4]), h.case([4, 5]), h.case([-M, M]),
         h.case([M, -M]), h.case([5, 4, 3, 2, 1]), h.case([1, 2, 3, 4, 5]), h.case([3, 3, 3, 3]), h.case([4, 4, 2, 2, 1]),
         h.case([7, 1, 7, 1, 7]), h.case([1, 7, 1, 7, 1])]
    for _ in range(34):
        n = rng.randint(1, 10)
        lo, hi = rng.choice([(-3, 3), (-20, 20), (-M, M)])
        t.append(h.case(h.ints(rng, n, lo, hi)))
    for _ in range(5):
        t.append(h.case(h.ints(rng, rng.randint(100, 3000), -M, M)))
    t.append(h.case(list(range(5000, -5000, -1))))                    # every element is a leader
    N = 10 ** 5
    t.append(h.stress(h.case(list(range(N - 1, 0, -1)) + [M])))       # decreasing, then the maximum last
    t.append(h.stress(h.case(h.ints(rng, N, -10 ** 4, 10 ** 4))))
    t.append(h.stress(h.case([-3] * N)))
    return t
