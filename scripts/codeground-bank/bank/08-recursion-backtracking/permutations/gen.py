def generate(rng, h):
    tests = [h.case([10]), h.case([-10]), h.case([0]), h.case([10, -10]), h.case([-10, 10]), h.case([2, 1]),
             h.case([1, 2, 3, 4, 5, 6, 7]), h.case([7, 6, 5, 4, 3, 2, 1]), h.case([-10, -9, -8, -7, -6, -5, -4]),
             h.case([10, 0, -10]), h.case([5, -5, 0, 3, -3])]
    for _ in range(30):
        tests.append(h.case(h.distinct(rng, rng.randint(1, 5), -10, 10)))
    for _ in range(12):
        tests.append(h.case(h.distinct(rng, 6, -10, 10)))
    tests.append(h.stress(h.case(h.distinct(rng, 7, -10, 10))))
    tests.append(h.stress(h.case([10, 9, 8, 7, 6, 5, 4])))
    tests.append(h.stress(h.case([-10, 10, -5, 5, 0, -1, 1])))
    return tests
