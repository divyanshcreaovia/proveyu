def generate(rng, h):
    tests = [h.case([0]), h.case([10000]), h.case([0, 10000]), h.case([10000, 0]), h.case([5, 5]), h.case([1, 2, 3]),
             h.case([3, 2, 1]), h.case([2, 1, 1, 2, 1, 1, 2]), h.case([0, 0, 0, 0]), h.case([10000] * 7),
             h.case([1, 100, 1, 1, 100, 1]), h.case([4, 1, 2, 7, 5, 3, 1]), h.case([6, 7, 1, 30, 8, 2, 4])]
    for _ in range(25):
        tests.append(h.case(h.ints(rng, rng.randint(1, 10), 0, rng.choice([5, 100, 10000]))))
    for _ in range(8):
        tests.append(h.case(h.ints(rng, rng.randint(50, 5000), 0, 10000)))
    n = 10 ** 5
    tests.append(h.stress(h.case(h.ints(rng, n, 0, 10000))))
    tests.append(h.stress(h.case([10000] * n)))
    tests.append(h.stress(h.case([rng.randint(0, 10000) if i % 3 else 0 for i in range(n)])))
    return tests
