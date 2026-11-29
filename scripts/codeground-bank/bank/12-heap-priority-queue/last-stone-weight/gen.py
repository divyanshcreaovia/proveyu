def generate(rng, h):
    tests = [h.case([1]), h.case([1000]), h.case([5, 5]), h.case([1, 1000]), h.case([1000] * 7), h.case([1000] * 8),
             h.case([2, 7, 4, 1, 8, 1]), h.case(list(range(1, 11))), h.case(list(range(10, 0, -1))), h.case([3, 3, 3]),
             h.case([1, 1, 1, 1, 1000]), h.case([999, 1000])]
    for _ in range(25):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 1, rng.choice([5, 30, 1000]))))
    for _ in range(12):
        n = rng.randint(50, 3000)
        tests.append(h.case(h.ints(rng, n, 1, rng.choice([10, 1000]))))
    tests.append(h.stress(h.case(h.ints(rng, 10**5, 1, 1000))))
    tests.append(h.stress(h.case([1000] * 10**5)))
    tests.append(h.stress(h.case([1 + i % 1000 for i in range(10**5 - 1)])))
    return tests
