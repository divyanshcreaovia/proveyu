def generate(rng, h):
    tests = [h.case([0, 999]), h.case([999, 0]), h.case([999, 999]), h.case([7, 7, 7]), h.case([0, 0, 0, 0, 0]),
             h.case([999] * 10), h.case([1, 999, 1, 999, 1, 999, 1]), h.case([999, 1, 999, 1, 999, 1, 999]),
             h.case([0, 999, 999, 0, 999, 999, 0]), h.case([5, 4, 3, 2, 1]), h.case([1, 2, 3, 4, 5, 6]),
             h.case([10, 15, 20, 25]), h.case([2, 999, 999, 2])]
    for _ in range(25):
        tests.append(h.case(h.ints(rng, rng.randint(2, 10), 0, rng.choice([5, 50, 999]))))
    for _ in range(8):
        tests.append(h.case(h.ints(rng, rng.randint(50, 2000), 0, 999)))
    n = 10 ** 4
    tests.append(h.stress(h.case(h.ints(rng, n, 0, 999))))
    tests.append(h.stress(h.case([999] * n)))
    tests.append(h.stress(h.case([0] * n)))
    tests.append(h.stress(h.case([rng.randint(0, 10) if i % 2 else rng.randint(900, 999) for i in range(n)])))
    return tests
