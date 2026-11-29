def generate(rng, h):
    M = 10 ** 4
    t = [h.case([0]), h.case([M]), h.case([0, M]), h.case([M, 0]), h.case([0, 0]), h.case([1, 2, 3, 4, 5]),
         h.case([5, 4, 3, 2, 1]), h.case([3, 8, 1, 4]), h.case([3, 8, 1, 9]), h.case([9, 1, 2, 0, 8]),
         h.case([2, 1, 2, 1, 0, 1, 2])]
    for _ in range(36):
        n = rng.randint(1, 10)
        t.append(h.case(h.ints(rng, n, 0, rng.choice([5, M]))))
    for _ in range(5):
        t.append(h.case(h.ints(rng, rng.randint(100, 3000), 0, M)))
    N = 10 ** 5
    t.append(h.stress(h.case(h.ints(rng, N, 0, M))))
    t.append(h.stress(h.case(sorted(h.ints(rng, N, 0, M), reverse=True))))
    t.append(h.stress(h.case([M - i * M // N for i in range(N // 2)] + [i * M // N for i in range(N // 2)])))
    return t
