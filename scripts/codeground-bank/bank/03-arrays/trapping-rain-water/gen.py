def generate(rng, h):
    M = 10 ** 4
    tests = [h.case([0]), h.case([M]), h.case([1, 0]), h.case([M, 0, M]), h.case([1, 2, 3, 4]), h.case([4, 3, 2, 1]),
             h.case([3, 3, 3]), h.case([0, 5, 0]), h.case([5, 0, 5, 0, 5]), h.case([2, 0, 1, 0, 3]), h.case([1, 0, 2, 0, 1]),
             h.case([5, 4, 1, 2]), h.case([0, 2, 0, 4, 0, 2, 0]), h.case([M, 0, 0, 0, 0, 0, 0, 0, 0, M - 1])]
    for _ in range(36):
        n = rng.randint(1, 12)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([3, 10, M]))))
    for _ in range(10):
        n = rng.randint(100, 1500)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([10, 1000, M]))))
    n = 10 ** 5
    tests.append(h.stress(h.case(h.ints(rng, n, 0, 999))))
    tests.append(h.stress(h.case([M] + h.ints(rng, n - 2, 0, 99) + [M])))
    v = [abs(i - n // 2) // 10 for i in range(n)]
    tests.append(h.stress(h.case(v)))
    return tests
