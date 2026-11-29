def generate(rng, h):
    tests = [h.case([0]), h.case([1]), h.case([0, 1]), h.case([1, 0]), h.case([0] * 10), h.case([1] * 10), h.case([0, 1] * 5),
             h.case([0] * 5 + [1] * 5), h.case([1, 1, 1, 0]), h.case([0, 0, 0, 1, 1]), h.case([1, 0, 1, 1, 1, 1, 0, 0])]
    for _ in range(40):
        n = rng.randint(1, 16)
        p = rng.choice([0.2, 0.5, 0.8])
        tests.append(h.case([1 if rng.random() < p else 0 for _ in range(n)]))
    for _ in range(10):
        n = rng.randint(100, 1000)
        p = rng.choice([0.1, 0.5, 0.6])
        tests.append(h.case([1 if rng.random() < p else 0 for _ in range(n)]))
    n = 100000
    tests.append(h.stress(h.case(h.ints(rng, n, 0, 1))))
    tests.append(h.stress(h.case([0] * n)))
    tests.append(h.stress(h.case([1 if rng.random() < 0.7 else 0 for _ in range(n)])))
    return tests
