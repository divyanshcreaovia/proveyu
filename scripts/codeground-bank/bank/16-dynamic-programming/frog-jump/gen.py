def generate(rng, h):
    tests = [h.case([0]), h.case([10000]), h.case([0, 10000]), h.case([10000, 0]), h.case([5, 5, 5, 5]),
             h.case([0, 10000, 0]), h.case([10, 30, 40, 20]), h.case([10, 10, 30]), h.case([1, 2, 3, 4, 5, 6]),
             h.case([0, 10000, 0, 10000, 0, 10000, 0]), h.case([30, 10, 60, 10, 60, 50]), h.case([9, 1, 8, 2, 7, 3])]
    for _ in range(25):
        tests.append(h.case(h.ints(rng, rng.randint(1, 10), 0, rng.choice([10, 100, 10000]))))
    for _ in range(8):
        tests.append(h.case(h.ints(rng, rng.randint(50, 5000), 0, 10000)))
    n = 10 ** 5
    tests.append(h.stress(h.case(h.ints(rng, n, 0, 10000))))
    tests.append(h.stress(h.case([7] * n)))
    tests.append(h.stress(h.case([0 if i % 2 else 10000 for i in range(n)])))
    return tests
