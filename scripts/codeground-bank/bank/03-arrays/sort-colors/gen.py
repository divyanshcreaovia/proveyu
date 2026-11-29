def generate(rng, h):
    tests = [h.case([1]), h.case([2]), h.case([2, 1, 0]), h.case([0, 1, 2]), h.case([2, 2, 2]), h.case([0, 0, 0, 0]),
             h.case([2, 2, 0, 0]), h.case([1, 0]), h.case([2, 1]), h.case([1, 2, 0, 1, 2, 0]), h.case([2, 0, 1, 2, 0, 1, 2, 0]),
             h.case([1, 1, 1, 0]), h.case([2, 1, 1, 1]), h.case([0, 2, 0, 2, 0, 2])]
    for _ in range(36):
        n = rng.randint(1, 12)
        k = rng.choice([2, 3, 3])
        lo = rng.randint(0, 3 - k)
        tests.append(h.case(h.ints(rng, n, lo, lo + k - 1)))
    for _ in range(12):
        tests.append(h.case(h.ints(rng, rng.randint(50, 5000), 0, 2)))
    n = 10 ** 5
    tests.append(h.stress(h.case(h.ints(rng, n, 0, 2))))
    tests.append(h.stress(h.case([2] * (n // 3) + [1] * (n // 3) + [0] * (n - 2 * (n // 3)))))
    tests.append(h.stress(h.case([2, 0] * (n // 2))))
    return tests
