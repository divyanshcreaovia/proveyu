def generate(rng, h):
    tests = [h.case([1]), h.case([10000]), h.case([5, 5]), h.case([1, 10000]), h.case([10000] * 9), h.case([1] * 10),
             h.case([1, 2, 3, 4, 5]), h.case([5, 4, 3, 2, 1]), h.case([2, 4, 3]), h.case([1, 8, 3, 5]),
             h.case([1, 1, 10000, 10000])]
    for _ in range(25):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 1, rng.choice([20, 10000]))))
    for _ in range(12):
        n = rng.randint(50, 3000)
        tests.append(h.case(h.ints(rng, n, 1, 10000)))
    tests.append(h.stress(h.case(h.ints(rng, 10**5, 1, 10000))))
    tests.append(h.stress(h.case([9999] * 10**5)))
    tests.append(h.stress(h.case(sorted(h.ints(rng, 10**5, 1, 2000)))))
    return tests
