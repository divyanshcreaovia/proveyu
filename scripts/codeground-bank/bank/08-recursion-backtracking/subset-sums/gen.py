def generate(rng, h):
    tests = [h.case([0] * 12), h.case([1000] * 12), h.case([1000]), h.case([0, 1000]), h.case([1, 2, 4, 8, 16, 32]),
             h.case(list(range(1, 13))), h.case(list(range(12, 0, -1))), h.case([3, 0, 3]), h.case([999, 1]),
             h.case([5, 5, 5, 5, 5]), h.case([1000, 0, 0, 1000])]
    for _ in range(25):
        tests.append(h.case(h.ints(rng, rng.randint(1, 8), 0, 20)))
    for _ in range(15):
        tests.append(h.case(h.ints(rng, rng.randint(1, 12), 0, 1000)))
    tests.append(h.stress(h.case(h.ints(rng, 12, 0, 1000))))
    tests.append(h.stress(h.case([2 ** i for i in range(10)] + [1000, 999])))
    tests.append(h.stress(h.case(h.ints(rng, 12, 900, 1000))))
    return tests
