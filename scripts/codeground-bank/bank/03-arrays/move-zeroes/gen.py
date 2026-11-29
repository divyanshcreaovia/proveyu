def generate(rng, h):
    M = 1000
    t = [h.case([1]), h.case([0, 0]), h.case([0, 5]), h.case([5, 0]), h.case([-M, 0, M]), h.case([0, 0, 0, 0, 7]),
         h.case([7, 0, 0, 0, 0]), h.case([1, 0, 2, 0, 3, 0]), h.case([0, -1, 0, -2, 0, -3]), h.case([3, 2, 1])]
    for _ in range(36):
        n = rng.randint(1, 10)
        p = rng.choice([0.2, 0.5, 0.8])
        t.append(h.case([0 if rng.random() < p else rng.randint(-M, M) for _ in range(n)]))
    for _ in range(5):
        n = rng.randint(100, 2000)
        t.append(h.case([0 if rng.random() < 0.4 else rng.randint(-M, M) for _ in range(n)]))
    N = 10 ** 5
    t.append(h.stress(h.case([0 if rng.random() < 0.3 else rng.randint(-M, M) for _ in range(N)])))
    t.append(h.stress(h.case([0] * N)))
    t.append(h.stress(h.case([0] * (N // 2) + [rng.randint(1, 9) for _ in range(N // 2)])))
    return t
