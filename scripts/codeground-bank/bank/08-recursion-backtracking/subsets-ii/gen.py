def generate(rng, h):
    tests = [h.case([10]), h.case([-10]), h.case([0, 0]), h.case([5] * 10), h.case([-10] * 10), h.case([1, 2]),
             h.case([2, 2, 1]), h.case([10, -10, 10, -10]), h.case(list(range(1, 11))), h.case([3, 3, 3, 1, 1, 2]),
             h.case([0, 1, 0, 1, 0, 1, 0, 1, 0, 1])]
    for _ in range(25):
        tests.append(h.case(h.ints(rng, rng.randint(1, 6), -3, 3)))
    for _ in range(10):
        tests.append(h.case(h.ints(rng, rng.randint(5, 9), -10, 10)))
    for _ in range(6):
        tests.append(h.case(h.ints(rng, rng.randint(7, 10), -2, 2)))
    tests.append(h.stress(h.case(h.distinct(rng, 10, -10, 10))))
    tests.append(h.stress(h.case(h.ints(rng, 10, -10, 10))))
    tests.append(h.stress(h.case([9, -9, 8, -8, 7, -7, 6, -6, 6, 9])))
    return tests
