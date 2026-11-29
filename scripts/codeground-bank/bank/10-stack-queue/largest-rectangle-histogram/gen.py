def generate(rng, h):
    M = 10**4
    tests = [h.case([0]), h.case([M]), h.case([2, 1, 5, 6, 2, 3]), h.case([2, 4]), h.case([0, 0, 0]), h.case([1, 1, 1, 1]),
             h.case([1, 2, 3, 4, 5]), h.case([5, 4, 3, 2, 1]), h.case([M, 0, M]), h.case([1, M, 1]), h.case([3, 1, 3, 1, 3]),
             h.case([2, 1, 2]), h.case([0, 5, 0]), h.case([M] * 7)]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([3, 10, M]))))
    for _ in range(8):
        n = rng.randint(50, 500)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([10, 1000, M]))))
    tests.append(h.case(sorted(h.ints(rng, 500, 0, M))))
    tests.append(h.case(sorted(h.ints(rng, 500, 0, M), reverse=True)))
    n = 10**5
    tests.append(h.stress(h.case([M] * n)))                                        # area 10^9
    tests.append(h.stress(h.case(sorted(h.ints(rng, n, 1, 9)))))                   # sorted with long runs of equal bars
    tests.append(h.stress(h.case(h.ints(rng, n, 0, 99))))
    tests.append(h.stress(h.case([i * 999 // n + rng.randint(0, 1) if i % 2 else 999 for i in range(n)])))
    return tests
