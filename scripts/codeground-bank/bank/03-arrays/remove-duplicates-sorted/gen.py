def generate(rng, h):
    M = 10 ** 4
    t = [h.case([0]), h.case([-M]), h.case([M]), h.case([1, 1]), h.case([1, 2]), h.case([-M, M]), h.case([-M, -M, M, M]),
         h.case([0, 0, 0, 0, 0, 1]), h.case([-1, 0, 0, 0, 0, 0]), h.case([1, 2, 2, 3, 3, 3, 4, 4, 4, 4])]
    for _ in range(34):
        n = rng.randint(1, 10)
        t.append(h.case(h.sorted_ints(rng, n, rng.choice([-3, -M]), rng.choice([3, M]))))
    for _ in range(6):
        n = rng.randint(100, 3000)
        t.append(h.case(h.sorted_ints(rng, n, -rng.choice([10, 1000, M]), M)))
    N = 10 ** 5
    t.append(h.stress(h.case(h.sorted_ints(rng, N, -M, M))))
    t.append(h.stress(h.case([-7] * N)))
    t.append(h.stress(h.case([v for v in range(-M, M) for _ in range(5)])))
    return t
