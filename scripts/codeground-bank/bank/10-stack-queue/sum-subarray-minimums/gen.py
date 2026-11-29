def generate(rng, h):
    M = 3 * 10**4
    tests = [h.case([1]), h.case([M]), h.case([M, M]), h.case([1, 1, 1, 1]), h.case([5, 4, 3, 2, 1]),
             h.case([1, 2, 3, 4, 5]), h.case([2, 1, 2]), h.case([1, M, 1]), h.case([M, 1, M]), h.case([3, 3, 1, 3, 3]),
             h.case([M] * 10)]
    for _ in range(36):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 1, rng.choice([3, 10, M]))))
    for _ in range(8):
        n = rng.randint(50, 300)
        tests.append(h.case(h.ints(rng, n, 1, rng.choice([5, 1000, M]))))
    n = 10**5
    tests.append(h.stress(h.case(h.ints(rng, n, 1, M))))
    tests.append(h.stress(h.case([M - 99 + rng.randint(0, 99) for _ in range(n)])))      # the answer needs the modulo
    tests.append(h.stress(h.case(sorted(h.ints(rng, n, 1, 99)))))                     # sorted, many equal values
    tests.append(h.stress(h.case([9] * n)))
    return tests
