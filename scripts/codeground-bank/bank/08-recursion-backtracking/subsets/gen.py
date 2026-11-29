def generate(rng, h):
    tests = [h.case([10]), h.case([-10]), h.case([0]), h.case([1, 2]), h.case([2, 1]), h.case([-10, 10]),
             h.case(list(range(1, 11))), h.case(list(range(10, 0, -1))), h.case(list(range(-10, 0))),
             h.case([10, -10, 0, 5, -5])]
    for _ in range(30):
        tests.append(h.case(h.distinct(rng, rng.randint(1, 6), -10, 10)))
    for _ in range(12):
        tests.append(h.case(h.distinct(rng, rng.randint(7, 9), -10, 10)))
    tests.append(h.stress(h.case(h.distinct(rng, 10, -10, 10))))
    tests.append(h.stress(h.case([10, 8, 6, 4, 2, 0, -2, -4, -6, -8])))
    tests.append(h.stress(h.case(h.distinct(rng, 10, -10, 10))))
    return tests
