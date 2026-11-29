def generate(rng, h):
    t = [h.case([0]), h.case([1, 1]), h.case([0, 1]), h.case([1, 0]), h.case([1, 1, 1, 1, 1]), h.case([0, 0, 0, 0, 0]),
         h.case([1, 0, 1, 0, 1, 0]), h.case([0, 1, 1, 0, 1, 1, 1]), h.case([1, 1, 1, 0, 1, 1]), h.case([0, 0, 1, 1, 0, 0])]
    for _ in range(36):
        n = rng.randint(1, 12)
        p = rng.choice([0.3, 0.5, 0.8])
        t.append(h.case([1 if rng.random() < p else 0 for _ in range(n)]))
    for _ in range(6):
        n = rng.randint(100, 5000)
        p = rng.choice([0.5, 0.9, 0.99])
        t.append(h.case([1 if rng.random() < p else 0 for _ in range(n)]))
    N = 10 ** 5
    t.append(h.stress(h.case([1] * N)))
    t.append(h.stress(h.case([0] * N)))
    t.append(h.stress(h.case([1 if rng.random() < 0.95 else 0 for _ in range(N - 50000)] + [0] + [1] * 49999)))
    t.append(h.stress(h.case([1 if rng.random() < 0.5 else 0 for _ in range(N)])))
    return t
